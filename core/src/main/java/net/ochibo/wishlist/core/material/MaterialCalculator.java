package net.ochibo.wishlist.core.material;

import net.ochibo.wishlist.core.inventory.InventorySnapshot;
import net.ochibo.wishlist.core.model.IngredientChoice;
import net.ochibo.wishlist.core.model.ResourceIdentity;
import net.ochibo.wishlist.core.model.ResolvedRecipe;
import net.ochibo.wishlist.core.model.Wishlist;
import net.ochibo.wishlist.core.model.WishlistEntry;
import net.ochibo.wishlist.core.recipe.RecipeResolver;
import net.ochibo.wishlist.core.tree.RecipeNode;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;

public final class MaterialCalculator {
    private final RecipeResolver resolver;
    private final InventoryAllocator allocator = new InventoryAllocator();

    private final boolean bounded;

    public MaterialCalculator(RecipeResolver resolver) { this(resolver, false); }

    private MaterialCalculator(RecipeResolver resolver, boolean bounded) {
        this.resolver = resolver;
        this.bounded = bounded;
    }

    /** UI quantities saturate rather than wrapping or preventing a saved list from opening. */
    public static MaterialCalculator forDisplay(RecipeResolver resolver) {
        return new MaterialCalculator(resolver, true);
    }

    private long add(long a, long b) {
        return bounded && b > Long.MAX_VALUE - a ? Long.MAX_VALUE : Math.addExact(a, b);
    }

    private long scale(long amount, long crafts) {
        return bounded && amount > Long.MAX_VALUE / crafts ? Long.MAX_VALUE : Math.multiplyExact(amount, crafts);
    }

    public MaterialCalculation calculate(List<Wishlist> wishlists, InventorySnapshot snapshot) {
        List<WishlistEntry> active = new ArrayList<>();
        List<WishlistEntry> completed = new ArrayList<>();
        for (Wishlist wishlist : wishlists) {
            for (WishlistEntry entry : wishlist.entries()) {
                (entry.completed() ? completed : active).add(entry);
            }
        }
        MaterialCalculation result = calculateEntries(active, snapshot, true);
        if (completed.isEmpty()) return result;
        // Completed trees remain visible, so calculate their labels separately without
        // allowing them to consume inventory or contribute to the material list.
        Map<UUID, NodeQuantity> quantities = new LinkedHashMap<>(result.nodeQuantities());
        quantities.putAll(calculateEntries(completed, snapshot, false).nodeQuantities());
        return new MaterialCalculation(result.rows(), Map.copyOf(quantities));
    }

    /** Craft events need only required counts for matching trees, never inventory allocation. */
    public Map<UUID, NodeQuantity> progressQuantities(List<WishlistEntry> entries) {
        var quantities = new LinkedHashMap<UUID, NodeQuantity>();
        for (Need leaf : plan(entries, quantities)) {
            if (leaf.node != null) quantities.put(leaf.node.id(), new NodeQuantity(leaf.craftedCount(), leaf.required));
        }
        return quantities;
    }

    private List<Need> plan(List<WishlistEntry> entries, Map<UUID, NodeQuantity> nodeQuantities) {
        List<Need> frontier = new ArrayList<>();
        for (WishlistEntry entry : entries) {
            if (entry.requestedCount() == 0) continue;
            ResolvedRecipe root = entry.resolve(resolver).orElse(null);
            frontier.add(root == null || !root.supported() ? Need.unexpandedRoot(entry)
                    : Need.root(entry, root, entry.requestedCount()));
        }

        // Expanded outputs consume no inventory. Resolve the whole plan first, so
        // a broad alternative cannot steal a deeper leaf's only usable item.
        List<Need> leaves = new ArrayList<>();
        while (!frontier.isEmpty()) {
            List<Need> next = new ArrayList<>();
            for (Need need : frontier) {
                long marked = Math.min(need.required, need.craftedCount());
                long missing = need.required - marked;
                if (missing > 0 && !need.shouldExpand()) {
                    leaves.add(need);
                    continue;
                }
                if (need.node != null) nodeQuantities.put(need.node.id(), new NodeQuantity(marked, need.required));
                if (missing > 0) expand(need, ceilDiv(missing, need.recipe.outputCount()), next);
            }
            frontier = next;
        }

        return leaves;
    }

    private MaterialCalculation calculateEntries(List<WishlistEntry> entries, InventorySnapshot snapshot,
                                                 boolean includeRows) {
        Map<UUID, NodeQuantity> nodeQuantities = new LinkedHashMap<>();
        List<Need> leaves = plan(entries, nodeQuantities);
        List<InventoryAllocator.Request> requests = new ArrayList<>(leaves.size());
        for (int i = 0; i < leaves.size(); i++) {
            Need leaf = leaves.get(i);
            requests.add(new InventoryAllocator.Request(i, leaf.ingredient, leaf.required - leaf.craftedCount()));
        }
        var allocation = allocator.allocate(requests, snapshot.counts());
        Map<String, LeafGroup> grouped = new LinkedHashMap<>();
        for (int i = 0; i < leaves.size(); i++) {
            Need leaf = leaves.get(i);
            long allocated = allocation.allocatedByRequest().getOrDefault(i, 0L);
            if (leaf.node != null) nodeQuantities.put(leaf.node.id(),
                    new NodeQuantity(allocated + leaf.craftedCount(), leaf.required));
            if (includeRows) grouped.computeIfAbsent(candidateSignature(leaf.ingredient.candidates()),
                    k -> new LeafGroup(leaf.ingredient))
                    .add(leaf.ingredient, leaf.required - leaf.craftedCount(), allocated);
        }
        if (!includeRows) return new MaterialCalculation(List.of(), Map.copyOf(nodeQuantities));
        Map<String, Long> remaining = new LinkedHashMap<>(snapshot.counts());
        allocation.usedByItem().forEach((key, used) -> remaining.computeIfPresent(key, (k, v) -> v - used));
        remaining.values().removeIf(count -> count <= 0);

        // Display real surplus only when a group's candidate set does not overlap another leaf group.
        List<LeafGroup> groups = new ArrayList<>(grouped.values());
        MaterialOverlapIndex overlap = new MaterialOverlapIndex();
        for (int i = 0; i < groups.size(); i++) overlap.add(i, groups.get(i).ingredient.candidates());
        for (int i = 0; i < groups.size(); i++) {
            LeafGroup group = groups.get(i);
            if (!overlap.overlaps(i, group.ingredient.candidates())) {
                long residual = remaining.entrySet().stream()
                        .filter(entry -> group.ingredient.candidates().stream()
                                .anyMatch(candidate -> ResourceIdentity.matches(candidate, entry.getKey())))
                        .mapToLong(Map.Entry::getValue).reduce(0L, this::add);
                group.owned = add(group.owned, residual);
            }
        }

        List<MaterialSummaryRow> rows = groups.stream()
                .map(g -> new MaterialSummaryRow(g.ingredient.displayKey(), g.ingredient.candidates(), g.owned, g.required))
                .sorted(Comparator.comparing(MaterialSummaryRow::displayKey))
                .toList();
        return new MaterialCalculation(rows, Map.copyOf(nodeQuantities));
    }

    private void expand(Need need, long crafts, List<Need> next) {
        List<RecipeNode> states = need.childStates();
        List<IngredientChoice> ingredients = need.recipe.ingredients();
        for (int i = 0; i < ingredients.size(); i++) {
            IngredientChoice base = ingredients.get(i);
            long required = scale(base.count(), crafts);
            RecipeNode node = i < states.size() ? states.get(i) : null;
            if (node != null && !base.candidates().equals(node.ingredient().candidates())) node = null;
            String selected = node == null ? null : node.selectedCandidateItemId();
            ResolvedRecipe recipe = null;
            if (node != null && node.selectedRecipe() != null) {
                String target = selected == null && base.isExact() ? base.candidates().get(0) : selected;
                recipe = target == null ? resolver.findByKey(node.selectedRecipe()).orElse(null)
                        : resolver.findByKey(node.selectedRecipe(), target).orElse(null);
                if (recipe != null) {
                    String output = recipe.outputItemId();
                    if (!node.acceptsSavedOutput(output)) recipe = null;
                    else if (selected == null) selected = output;
                }
            }
            IngredientChoice choice = selected == null ? base : IngredientChoice.exact(selected, required);
            next.add(new Need(node, choice, required, recipe, null));
        }
    }

    private static String candidateSignature(List<String> candidates) {
        return String.join("\u0000", candidates.stream().distinct().sorted().toList());
    }

    private static boolean betterDisplayKey(String candidate, String current) {
        if (candidate == null || candidate.isBlank()) return false;
        if (current == null || current.isBlank()) return true;
        return candidate.startsWith("#") && !current.startsWith("#");
    }

    private static long ceilDiv(long a, long b) { return a == 0 ? 0 : 1 + ((a - 1) / b); }

    private record Need(RecipeNode node, IngredientChoice ingredient, long required, ResolvedRecipe recipe, WishlistEntry rootEntry) {
        static Need root(WishlistEntry entry, ResolvedRecipe recipe, long required) {
            return new Need(null, IngredientChoice.exact(entry.outputItemId(), required), required, recipe, entry);
        }
        static Need unexpandedRoot(WishlistEntry entry) {
            return new Need(null, IngredientChoice.exact(entry.outputItemId(), entry.requestedCount()),
                    entry.requestedCount(), null, entry);
        }
        boolean shouldExpand() { return (rootEntry != null && recipe != null && recipe.supported())
                || (node != null && node.expanded() && recipe != null && recipe.supported()); }
        List<RecipeNode> childStates() { return rootEntry != null ? rootEntry.children() : (node == null ? List.of() : node.children()); }
        long craftedCount() { return rootEntry != null ? rootEntry.craftedCount() : node == null ? 0 : node.craftedCount(); }
    }
    private final class LeafGroup {
        IngredientChoice ingredient; long required; long owned;
        LeafGroup(IngredientChoice ingredient) { this.ingredient=ingredient; }
        void add(IngredientChoice source, long r, long o) {
            if (betterDisplayKey(source.displayKey(), ingredient.displayKey())) {
                ingredient = new IngredientChoice(source.displayKey(), ingredient.candidates(), ingredient.count());
            }
            required = MaterialCalculator.this.add(required, r);
            owned = MaterialCalculator.this.add(owned, o);
        }
    }
}
