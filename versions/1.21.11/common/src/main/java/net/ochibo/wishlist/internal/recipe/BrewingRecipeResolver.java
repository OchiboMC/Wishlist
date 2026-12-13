package net.ochibo.wishlist.internal.recipe;

import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.alchemy.PotionBrewing;
import net.minecraft.world.item.alchemy.PotionContents;
import net.minecraft.core.component.DataComponents;
import net.minecraft.world.item.alchemy.Potions;
import net.ochibo.wishlist.core.model.IngredientChoice;
import net.ochibo.wishlist.core.model.RecipeKey;
import net.ochibo.wishlist.core.model.ResolvedRecipe;
import net.ochibo.wishlist.core.model.ResourceIdentity;
import net.ochibo.wishlist.core.recipe.RecipeResolver;
import net.ochibo.wishlist.core.utils.StackResolver;

import java.util.*;

/** Derives an acyclic shortest brewing route from Minecraft's actual mix function.
 * No potion-effect or modifier table is duplicated here. Water is the terminal.
 * Uses the same three-bottle batch as EMI: three inputs and one reagent.
 */
public final class BrewingRecipeResolver implements RecipeResolver {
    private Map<RecipeKey, ResolvedRecipe> recipes;
    private final PotionBrewing brewing;

    public BrewingRecipeResolver() { this(currentBrewing()); }
    public BrewingRecipeResolver(PotionBrewing brewing) { this.brewing = java.util.Objects.requireNonNull(brewing); }
    private static PotionBrewing currentBrewing() {
        var client = net.minecraft.client.Minecraft.getInstance();
        return client != null && client.level != null ? client.level.potionBrewing()
                : PotionBrewing.bootstrap(net.minecraft.world.flag.FeatureFlags.VANILLA_SET);
    }

    private void initialize() {
        if (recipes != null) return;
        var found = new LinkedHashMap<RecipeKey, ResolvedRecipe>();
        List<ItemStack> reagents = new ArrayList<>();
        for (var item : BuiltInRegistries.ITEM) {
            ItemStack stack = new ItemStack(item);
            if (brewing.isIngredient(stack)) reagents.add(stack);
        }
        reagents.sort(Comparator.comparing(StackResolver::id));
        var pending = new ArrayDeque<ItemStack>();
        var visited = new HashSet<String>();
        ItemStack water = PotionContents.createItemStack(Items.POTION, Potions.WATER);
        visited.add(StackResolver.id(water));
        pending.add(water);
        while (!pending.isEmpty()) {
            ItemStack input = pending.remove();
            for (ItemStack reagent : reagents) {
                if (!brewing.hasMix(input, reagent)) continue;
                ItemStack output = brewing.mix(reagent, input);
                // Loader brewing registries can also contain arbitrary item recipes.
                // Only the three vanilla bottle types have this resolver's batch contract.
                if (!(output.is(Items.POTION) || output.is(Items.SPLASH_POTION)
                        || output.is(Items.LINGERING_POTION)) || output.getCount() != 1) continue;
                PotionContents contents = output.getOrDefault(DataComponents.POTION_CONTENTS, PotionContents.EMPTY);
                if (!contents.customEffects().isEmpty() || contents.potion().isEmpty()
                        || contents.potion().get().unwrapKey().isEmpty()) continue;
                if (!ItemSemantics.matches(output, PotionContents.createItemStack(output.getItem(), contents.potion().get()))) continue;
                String outputId = StackResolver.id(output);
                if (!visited.add(outputId)) continue;
                String container = BuiltInRegistries.ITEM.getKey(output.getItem()).getPath();
                String potion = contents.potion().get().unwrapKey().get().identifier().toString().replace(':', '/');
                RecipeKey key = new RecipeKey("wishlist:brewing/" + container + "/" + potion);
                found.put(key, ResolvedRecipe.supported(key, outputId, 3,
                        List.of(choice(input, 3), choice(reagent, 1))));
                pending.add(output);
            }
        }
        recipes = Collections.unmodifiableMap(found);
    }

    private static IngredientChoice choice(ItemStack stack, long amount) {
        String id = StackResolver.id(stack);
        return new IngredientChoice(id, List.of(id), amount);
    }

    @Override public Optional<ResolvedRecipe> findByKey(RecipeKey key) {
        initialize();
        return Optional.ofNullable(recipes.get(key));
    }

    @Override public Optional<ResolvedRecipe> findByKey(RecipeKey key, String targetItemId) {
        return findByKey(key).filter(recipe -> targetItemId == null || targetItemId.isBlank()
                || ResourceIdentity.matches(targetItemId, recipe.outputItemId()));
    }

    @Override public List<ResolvedRecipe> findForOutput(String itemId) {
        initialize();
        return recipes.values().stream().filter(recipe -> ResourceIdentity.matches(itemId, recipe.outputItemId())).toList();
    }

    @Override public boolean isAuthoritativeForOutput(String itemId) {
        ItemStack target = StackResolver.stack(itemId);
        if (target.isEmpty()) return false;
        // Custom effects are deliberately outside the vanilla mix graph.
        if (!target.getOrDefault(DataComponents.POTION_CONTENTS, PotionContents.EMPTY).customEffects().isEmpty()) return false;
        String water = StackResolver.id(PotionContents.createItemStack(Items.POTION, Potions.WATER));
        return itemId.equals(water) || !findForOutput(itemId).isEmpty();
    }
}
