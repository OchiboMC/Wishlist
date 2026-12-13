package net.ochibo.wishlist.internal.recipe;

import net.ochibo.wishlist.api.recipe.ExpansionPlan;
import net.ochibo.wishlist.api.recipe.ExpansionProblem;
import net.ochibo.wishlist.api.recipe.ItemRequirement;
import net.ochibo.wishlist.api.recipe.OutputOption;
import net.ochibo.wishlist.spi.recipe.RecipeExpansionDecision;
import net.ochibo.wishlist.spi.recipe.RecipeExpansionRequest;
import net.ochibo.wishlist.platform.WishlistPlatform;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.crafting.*;

import java.util.Arrays;
import java.util.List;
import java.util.Set;

/** Only exact vanilla classes carry the vanilla consumption contract. */
public final class NativeRecipeInterpreter {
    private static final Set<Class<?>> EXACT = Set.of(ShapedRecipe.class, ShapelessRecipe.class,
            SmeltingRecipe.class, BlastingRecipe.class, SmokingRecipe.class,
            CampfireCookingRecipe.class, StonecutterRecipe.class,
            SmithingTransformRecipe.class, SmithingTrimRecipe.class);

    public RecipeExpansionDecision expand(RecipeExpansionRequest<?> request) {
        Recipe<?> recipe = request.recipe();
        RecipeExpansionDecision special = new SpecialCraftingInterpreter().expand(request);
        if (special.kind() != RecipeExpansionDecision.Kind.DECLINE) return special;
        if (!EXACT.contains(recipe.getClass())) return RecipeExpansionDecision.decline();
        if (recipe.isSpecial()) return blocked("Special recipe semantics require a handler");
        if (recipe instanceof SmithingTrimRecipe trim) return expandTrim(request, trim);
        ItemStack output = recipe.getResultItem(request.registryAccess());
        ItemStack fixedResult = output;
        ItemStack requested = request.targetOutput();
        boolean smithingInheritedTag = recipe instanceof SmithingTransformRecipe
                && !requested.isEmpty() && !requested.getComponentsPatch().isEmpty() && !output.isEmpty()
                && requested.getItem() == output.getItem();
        if (output.isEmpty() || (!smithingInheritedTag && !matchesRequestedTarget(requested, output, request.registryAccess()))) {
            return blocked("Recipe does not produce the requested target");
        }
        if (smithingInheritedTag) output = requested.copyWithCount(output.getCount());
        var plan = ExpansionPlan.builder(output, output.getCount())
                .addOutput(OutputOption.of(output, output.getCount(), 1));
        List<Ingredient> recipeIngredients;
        try {
            recipeIngredients = recipe instanceof SmithingTransformRecipe smithing
                    ? smithingIngredients(smithing, request.registryAccess()) : recipe.getIngredients();
        } catch (RuntimeException error) {
            return blocked("Smithing ingredients could not be read");
        }
        for (int index = 0; index < recipeIngredients.size(); index++) {
            final int slot = index;
            Ingredient ingredient = recipeIngredients.get(index);
            if (ingredient.isEmpty()) continue;
            // Custom predicates may encode conditions beyond their display candidates.
            if (!WishlistPlatform.isVanillaIngredient(ingredient)) return blocked("Custom ingredient requires a semantic handler");
            var candidates = Arrays.stream(ingredient.getItems()).filter(stack -> !stack.isEmpty())
                    .map(stack -> {
                        ItemStack candidate = new ItemStack(stack.getItem());
                        // Vanilla Ingredient tests the item, not arbitrary NBT. Only
                        // the smithing base must carry inherited result data.
                        if (smithingInheritedTag && slot == 1)
                            candidate.applyComponents(requested.getComponentsPatch().forget(
                                    type -> fixedResult.getComponentsPatch().get(type) != null));
                        return candidate;
                    })
                    .filter(candidate -> {
                        if (!smithingInheritedTag || slot != 1) return true;
                        ItemStack template = usable(recipeIngredients.get(0)).stream().findFirst().orElse(ItemStack.EMPTY);
                        ItemStack addition = usable(recipeIngredients.get(2)).stream().findFirst().orElse(ItemStack.EMPTY);
                        ItemStack produced = ((SmithingTransformRecipe) recipe).assemble(
                                new net.minecraft.world.SimpleContainer(template, candidate, addition), request.registryAccess());
                        return matchesRequestedTarget(requested, produced, request.registryAccess());
                    })
                    .toList();
            if (candidates.isEmpty()) return blocked("Ingredient has no usable alternatives");
            // Ingredient slots consume their supplied stack once. A returned bucket
            // is a byproduct, not a reason to reject e.g. cake or honey recipes.
            plan.addItem(ItemRequirement.of(candidates, 1));
            List<ItemStack> remainders = candidates.stream().map(WishlistPlatform::craftingRemainder).toList();
            ItemStack returned = remainders.get(0);
            if (!returned.isEmpty() && remainders.stream().allMatch(other ->
                    other.getCount() == returned.getCount() && ItemStack.isSameItemSameComponents(returned, other))) {
                plan.addOutput(OutputOption.of(returned, returned.getCount(), 1));
            }
        }
        return RecipeExpansionDecision.resolved(plan.build());
    }

    private static List<Ingredient> smithingIngredients(SmithingTransformRecipe recipe, net.minecraft.core.RegistryAccess registries) {
        return smithingIngredients(recipe, RecipeSerializer.SMITHING_TRANSFORM, registries);
    }

    private static <R extends SmithingRecipe> List<Ingredient> smithingIngredients(R recipe, RecipeSerializer<R> serializer, net.minecraft.core.RegistryAccess registries) {
        // The public recipe codec names all three operands; no private-field or packet-layout dependency.
        var ops = registries.createSerializationContext(net.minecraft.nbt.NbtOps.INSTANCE);
        var data = serializer.codec().codec().encodeStart(ops, recipe).getOrThrow();
        var compound = (net.minecraft.nbt.CompoundTag) data;
        return List.of(Ingredient.CODEC.parse(ops, compound.get("template")).getOrThrow(),
                Ingredient.CODEC.parse(ops, compound.get("base")).getOrThrow(),
                Ingredient.CODEC.parse(ops, compound.get("addition")).getOrThrow());
    }

    private static RecipeExpansionDecision expandTrim(RecipeExpansionRequest<?> request, SmithingTrimRecipe recipe) {
        ItemStack requested = request.targetOutput();
        if (requested.isEmpty() || !recipe.isBaseIngredient(requested))
            return blocked("Smithing trim cannot produce the requested target");
        List<Ingredient> ingredients;
        try {
            ingredients = smithingIngredients(recipe, RecipeSerializer.SMITHING_TRIM, request.registryAccess());
        } catch (RuntimeException error) {
            return blocked("Smithing trim ingredients could not be read");
        }
        if (ingredients.stream().anyMatch(ingredient -> !WishlistPlatform.isVanillaIngredient(ingredient)))
            return blocked("Custom smithing trim ingredient requires a semantic handler");
        List<ItemStack> templates = usable(ingredients.get(0));
        List<ItemStack> bases = usable(ingredients.get(1));
        List<ItemStack> additions = usable(ingredients.get(2));
        for (ItemStack template : templates) {
            for (ItemStack originalBase : bases) {
                if (originalBase.getItem() != requested.getItem()) continue;
                ItemStack base = originalBase.copy();
                base.applyComponents(requested.getComponentsPatch());
                base.remove(net.minecraft.core.component.DataComponents.TRIM);
                for (ItemStack addition : additions) {
                    net.minecraft.world.SimpleContainer container = new net.minecraft.world.SimpleContainer(template, base, addition);
                    ItemStack produced = recipe.assemble(container, request.registryAccess());
                    if (produced.isEmpty() || !matchesRequestedTarget(requested, produced, request.registryAccess())) continue;
                    if (WishlistPlatform.hasCraftingRemainingItem(template)
                            || WishlistPlatform.hasCraftingRemainingItem(base)
                            || WishlistPlatform.hasCraftingRemainingItem(addition))
                        return blocked("Crafting remainder consumption requires a semantic handler");
                    var plan = ExpansionPlan.builder(requested, 1)
                            .addOutput(OutputOption.of(requested, 1, 1));
                    plan.addItem(ItemRequirement.of(List.of(template), 1));
                    plan.addItem(ItemRequirement.of(List.of(base), 1));
                    plan.addItem(ItemRequirement.of(List.of(addition), 1));
                    return RecipeExpansionDecision.resolved(plan.build());
                }
            }
        }
        return blocked("No smithing trim combination produces the requested target");
    }

    private static List<ItemStack> usable(Ingredient ingredient) {
        return Arrays.stream(ingredient.getItems()).filter(stack -> !stack.isEmpty()).toList();
    }

    private static boolean matchesRequestedTarget(ItemStack requested, ItemStack actual, net.minecraft.core.RegistryAccess registries) {
        if (requested.isEmpty() || actual.isEmpty() || requested.getItem() != actual.getItem()) return false;
        return ItemSemantics.matches(requested, actual, registries);
    }

    private static RecipeExpansionDecision blocked(String message) {
        return RecipeExpansionDecision.blocked(ExpansionProblem.of(
                ResourceLocation.tryParse("wishlist:unsupported_native_semantics"), message));
    }
}
