package net.ochibo.wishlist.internal.recipe;

import net.ochibo.wishlist.api.recipe.ExpansionPlan;
import net.ochibo.wishlist.api.recipe.ExpansionProblem;
import net.ochibo.wishlist.api.recipe.ItemRequirement;
import net.ochibo.wishlist.api.recipe.OutputOption;
import net.ochibo.wishlist.spi.recipe.RecipeExpansionDecision;
import net.ochibo.wishlist.spi.recipe.RecipeExpansionRequest;
import net.ochibo.wishlist.platform.WishlistPlatform;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.crafting.*;
import io.netty.buffer.Unpooled;

import java.util.Arrays;
import java.util.List;
import java.util.Set;

/** Only exact vanilla classes carry the vanilla consumption contract. */
public final class NativeRecipeInterpreter {
    private static final Set<Class<?>> EXACT = Set.of(ShapedRecipe.class, ShapelessRecipe.class,
            SmeltingRecipe.class, BlastingRecipe.class, SmokingRecipe.class,
            CampfireCookingRecipe.class, StonecutterRecipe.class,
            UpgradeRecipe.class);

    public RecipeExpansionDecision expand(RecipeExpansionRequest<?> request) {
        Recipe<?> recipe = request.recipe();
        RecipeExpansionDecision special = new SpecialCraftingInterpreter().expand(request);
        if (special.kind() != RecipeExpansionDecision.Kind.DECLINE) return special;
        if (!EXACT.contains(recipe.getClass())) return RecipeExpansionDecision.decline();
        if (recipe.isSpecial()) return blocked("Special recipe semantics require a handler");
        ItemStack output = recipe.getResultItem();
        ItemStack requested = request.targetOutput();
        boolean smithingInheritedTag = recipe instanceof UpgradeRecipe
                && !requested.isEmpty() && requested.hasTag() && !output.isEmpty()
                && requested.getItem() == output.getItem();
        if (output.isEmpty() || (!smithingInheritedTag && !matchesRequestedTarget(requested, output))) {
            return blocked("Recipe does not produce the requested target");
        }
        if (smithingInheritedTag) output = WishlistPlatform.copyWithCount(requested, output.getCount());
        var plan = ExpansionPlan.builder(output, output.getCount())
                .addOutput(OutputOption.of(output, output.getCount(), 1));
        List<Ingredient> recipeIngredients;
        try {
            recipeIngredients = recipe instanceof UpgradeRecipe smithing
                    ? smithingIngredients(smithing) : recipe.getIngredients();
        } catch (RuntimeException error) {
            return blocked("Smithing ingredients could not be read");
        }
        for (int index = 0; index < recipeIngredients.size(); index++) {
            final int slot = index;
            Ingredient ingredient = recipeIngredients.get(index);
            if (ingredient.isEmpty()) continue;
            // Custom predicates may encode conditions beyond their display candidates.
            if (ingredient.getClass() != Ingredient.class) return blocked("Custom ingredient requires a semantic handler");
            var candidates = Arrays.stream(ingredient.getItems()).filter(stack -> !stack.isEmpty())
                    .map(stack -> {
                        ItemStack candidate = stack.copy();
                        // Vanilla Ingredient tests the item, not arbitrary NBT. Only
                        // the smithing base must carry inherited result data.
                        candidate.setTag(null);
                        if (smithingInheritedTag && slot == 0)
                            candidate.setTag(requested.getTag().copy());
                        return candidate;
                    })
                    .toList();
            if (candidates.isEmpty()) return blocked("Ingredient has no usable alternatives");
            // Ingredient slots consume their supplied stack once. A returned bucket
            // is a byproduct, not a reason to reject e.g. cake or honey recipes.
            plan.addItem(ItemRequirement.of(candidates, 1));
            List<ItemStack> remainders = candidates.stream().map(WishlistPlatform::craftingRemainder).toList();
            ItemStack returned = remainders.get(0);
            if (!returned.isEmpty() && remainders.stream().allMatch(other ->
                    other.getCount() == returned.getCount() && ItemStack.isSameItemSameTags(returned, other))) {
                plan.addOutput(OutputOption.of(returned, returned.getCount(), 1));
            }
        }
        return RecipeExpansionDecision.resolved(plan.build());
    }

    private static List<Ingredient> smithingIngredients(UpgradeRecipe recipe) {
        // Vanilla's smithing transform stores the base and addition but does not expose
        // them through Recipe#getIngredients. Its network codec exposes their order.
        FriendlyByteBuf buffer = new FriendlyByteBuf(Unpooled.buffer());
        try {
            RecipeSerializer.SMITHING.toNetwork(buffer, recipe);
            return List.of(Ingredient.fromNetwork(buffer), Ingredient.fromNetwork(buffer));
        } finally {
            buffer.release();
        }
    }

    private static boolean matchesRequestedTarget(ItemStack requested, ItemStack actual) {
        if (requested.isEmpty() || actual.isEmpty() || requested.getItem() != actual.getItem()) return false;
        return ItemSemantics.matches(requested, actual);
    }

    private static RecipeExpansionDecision blocked(String message) {
        return RecipeExpansionDecision.blocked(ExpansionProblem.of(
                ResourceLocation.tryParse("wishlist:unsupported_native_semantics"), message));
    }
}
