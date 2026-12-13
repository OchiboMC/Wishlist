package net.ochibo.wishlist.core.workspace;

import net.ochibo.wishlist.core.material.NodeQuantity;
import net.ochibo.wishlist.core.model.ResourceIdentity;
import net.ochibo.wishlist.core.model.Wishlist;
import net.ochibo.wishlist.core.model.WishlistEntry;
import net.ochibo.wishlist.core.tree.RecipeNode;

import net.ochibo.wishlist.core.material.MaterialCalculator;
import net.ochibo.wishlist.core.recipe.RecipeResolver;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.UUID;

/** Allocates one actual crafting output to at most one unfinished tree target. */
public final class CraftProgressRecorder {
    private CraftProgressRecorder() {}

    public static boolean record(Wishlist wishlist, Map<UUID, NodeQuantity> quantities,
                                 String outputId, long count) {
        return consume(wishlist, quantities, outputId, count) != count;
    }

    /** Only visible lists participate. Spend a single result budget in active-list order. */
    public static List<Wishlist> recordSelected(WishlistWorkspace workspace, RecipeResolver resolver,
                                                 String outputId, long count) {
        var selected = new ArrayList<>(workspace.selectedWishlists());
        workspace.active().ifPresent(active -> { if (selected.remove(active)) selected.add(0, active); });
        var changed = new ArrayList<Wishlist>();
        for (Wishlist list : selected) {
            if (count <= 0) break;
            var branches = new ArrayList<WishlistEntry>();
            boolean root = false;
            for (WishlistEntry entry : list.entries()) {
                if (entry.completed()) continue;
                if (ResourceIdentity.matches(entry.outputItemId(), outputId)) root = true;
                if (contains(entry.children(), outputId)) branches.add(entry);
            }
            if (!root && branches.isEmpty()) continue;
            Map<UUID, NodeQuantity> quantities = branches.isEmpty() ? Map.of()
                    : MaterialCalculator.forDisplay(resolver).progressQuantities(branches);
            long remaining = consume(list, quantities, outputId, count);
            if (remaining != count) changed.add(list);
            count = remaining;
        }
        return changed;
    }

    private static boolean contains(List<RecipeNode> nodes, String outputId) {
        for (RecipeNode node : nodes) {
            if (matches(node, outputId) || node.expanded() && contains(node.children(), outputId)) return true;
        }
        return false;
    }

    private static boolean matches(RecipeNode node, String outputId) {
        return node.selectedCandidateItemId() != null
                ? ResourceIdentity.matches(node.selectedCandidateItemId(), outputId)
                : node.ingredient().candidates().stream().anyMatch(candidate -> ResourceIdentity.matches(candidate, outputId));
    }

    private static long consume(Wishlist wishlist, Map<UUID, NodeQuantity> quantities, String outputId, long count) {
        if (count <= 0) return count;
        long remaining = count;
        for (WishlistEntry entry : wishlist.entries()) {
            if (entry.completed()) continue;
            if (ResourceIdentity.matches(entry.outputItemId(), outputId)) {
                long taken = Math.min(remaining, entry.requestedCount() - entry.craftedCount());
                if (taken > 0) {
                    entry.setCraftedCount(entry.craftedCount() + taken);
                    remaining -= taken;
                }
            }
            if (remaining == 0) break;
            for (RecipeNode node : entry.children()) {
                remaining = recordNode(node, quantities, outputId, remaining);
                if (remaining == 0) break;
            }
            if (remaining == 0) break;
        }
        if (remaining != count) wishlist.touch();
        return remaining;
    }

    private static long recordNode(RecipeNode node, Map<UUID, NodeQuantity> quantities,
                                   String outputId, long remaining) {
        NodeQuantity quantity = quantities.get(node.id());
        if (quantity == null) return remaining;
        long requested = quantity.required();
        if (matches(node, outputId)) {
            long taken = Math.min(remaining, Math.max(0, requested - node.craftedCount()));
            if (taken > 0) {
                node.addCrafted(taken, requested);
                remaining -= taken;
            }
        }
        if (!node.expanded()) return remaining;
        for (RecipeNode child : node.children()) {
            remaining = recordNode(child, quantities, outputId, remaining);
            if (remaining == 0) break;
        }
        return remaining;
    }
}
