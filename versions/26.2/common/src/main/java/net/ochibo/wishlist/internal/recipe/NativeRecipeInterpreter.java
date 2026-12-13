package net.ochibo.wishlist.internal.recipe;

import net.ochibo.wishlist.api.recipe.ExpansionPlan;
import net.ochibo.wishlist.api.recipe.ExpansionProblem;
import net.ochibo.wishlist.api.recipe.ItemRequirement;
import net.ochibo.wishlist.api.recipe.OutputOption;
import net.ochibo.wishlist.spi.recipe.RecipeExpansionDecision;
import net.ochibo.wishlist.spi.recipe.RecipeExpansionRequest;
import net.ochibo.wishlist.platform.WishlistPlatform;
import net.minecraft.resources.Identifier;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.crafting.*;

import java.util.List;
import java.util.Optional;
import java.util.Set;

/** Only exact vanilla classes carry the vanilla consumption contract. */
public final class NativeRecipeInterpreter {
    private static final Set<Class<?>> EXACT = Set.of(ShapedRecipe.class, ShapelessRecipe.class,
            SmeltingRecipe.class, BlastingRecipe.class, SmokingRecipe.class,
            CampfireCookingRecipe.class, StonecutterRecipe.class,
            SmithingTransformRecipe.class, SmithingTrimRecipe.class, TransmuteRecipe.class);

    public RecipeExpansionDecision expand(RecipeExpansionRequest<?> request) {
        Recipe<?> recipe = request.recipe();
        RecipeExpansionDecision special = new SpecialCraftingInterpreter().expand(request);
        if (special.kind() != RecipeExpansionDecision.Kind.DECLINE) return special;
        if (!EXACT.contains(recipe.getClass())) return RecipeExpansionDecision.decline();
        if (recipe.isSpecial()) return blocked("Special recipe semantics require a handler");
        if (recipe instanceof SmithingTrimRecipe trim) return expandTrim(request, trim);
        ItemStack output = primaryResult(recipe, request.registryAccess());
        ItemStack fixedResult = output;
        ItemStack requested = request.targetOutput();
        boolean inheritedTag = (recipe instanceof SmithingTransformRecipe || recipe instanceof TransmuteRecipe)
                && !requested.isEmpty() && !requested.getComponentsPatch().isEmpty() && !output.isEmpty()
                && requested.getItem() == output.getItem();
        if (output.isEmpty() || (!inheritedTag && !matchesRequestedTarget(requested, output, request.registryAccess()))) {
            return blocked("Recipe does not produce the requested target");
        }
        if (inheritedTag) output = requested.copyWithCount(output.getCount());
        var plan = ExpansionPlan.builder(output, output.getCount())
                .addOutput(OutputOption.of(output, output.getCount(), 1));
        List<Optional<Ingredient>> recipeIngredients;
        try {
            recipeIngredients = recipe instanceof SmithingTransformRecipe smithing
                    ? List.of(smithing.templateIngredient(), Optional.of(smithing.baseIngredient()), smithing.additionIngredient())
                    : recipe.placementInfo().ingredients().stream().map(Optional::of).toList();
        } catch (RuntimeException error) {
            return blocked("Recipe ingredients could not be read");
        }
        int baseSlot = recipe instanceof SmithingTransformRecipe ? 1 : 0;
        for (int index = 0; index < recipeIngredients.size(); index++) {
            final int slot = index;
            Optional<Ingredient> optIngredient = recipeIngredients.get(index);
            if (optIngredient.isEmpty()) continue;
            Ingredient ingredient = optIngredient.get();
            if (ingredient.isEmpty()) continue;
            // Custom predicates may encode conditions beyond their display candidates.
            if (!WishlistPlatform.isVanillaIngredient(ingredient)) return blocked("Custom ingredient requires a semantic handler");
            var candidates = usable(ingredient).stream()
                    .map(ItemStack::copy)
                    .map(candidate -> {
                        // Vanilla Ingredient tests the item, not arbitrary NBT. Only
                        // the base must carry inherited result data.
                        if (inheritedTag && slot == baseSlot) {
                            var fixedPatchTypes = fixedResult.getComponentsPatch().entrySet().stream()
                                    .map(java.util.Map.Entry::getKey)
                                    .collect(java.util.stream.Collectors.toSet());
                            candidate.applyComponents(requested.getComponentsPatch().forget(fixedPatchTypes::contains));
                        }
                        return candidate;
                    })
                    .filter(candidate -> {
                        if (!inheritedTag || slot != baseSlot) return true;
                        if (recipe instanceof SmithingTransformRecipe smithing) {
                            ItemStack template = recipeIngredients.get(0).flatMap(i -> usable(i).stream().findFirst()).orElse(ItemStack.EMPTY);
                            ItemStack addition = recipeIngredients.get(2).flatMap(i -> usable(i).stream().findFirst()).orElse(ItemStack.EMPTY);
                            ItemStack produced = smithing.assemble(
                                    new SmithingRecipeInput(template, candidate, addition));
                            return matchesRequestedTarget(requested, produced, request.registryAccess());
                        }
                        if (recipe instanceof TransmuteRecipe transmute) {
                            ItemStack material = recipeIngredients.size() > 1
                                    ? recipeIngredients.get(1).flatMap(i -> usable(i).stream().findFirst()).orElse(ItemStack.EMPTY)
                                    : ItemStack.EMPTY;
                            ItemStack produced = transmute.assemble(
                                    CraftingInput.of(2, 1, List.of(candidate, material)));
                            return matchesRequestedTarget(requested, produced, request.registryAccess());
                        }
                        return true;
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

    public static ItemStack primaryResult(Recipe<?> recipe, net.minecraft.core.RegistryAccess registries) {
        var displays = recipe.display();
        if (displays.isEmpty()) return ItemStack.EMPTY;
        var context = new net.minecraft.util.context.ContextMap.Builder()
                .withParameter(net.minecraft.world.item.crafting.display.SlotDisplayContext.REGISTRIES, registries)
                .create(net.minecraft.world.item.crafting.display.SlotDisplayContext.CONTEXT);
        return displays.get(0).result().resolveForFirstStack(context);
    }

    private static RecipeExpansionDecision expandTrim(RecipeExpansionRequest<?> request, SmithingTrimRecipe recipe) {
        ItemStack requested = request.targetOutput();
        if (requested.isEmpty() || !recipe.baseIngredient().test(requested))
            return blocked("Smithing trim cannot produce the requested target");
        Optional<Ingredient> templateOpt = recipe.templateIngredient();
        Ingredient baseIng = recipe.baseIngredient();
        Optional<Ingredient> additionOpt = recipe.additionIngredient();
        if (templateOpt.stream().anyMatch(i -> !WishlistPlatform.isVanillaIngredient(i))
                || !WishlistPlatform.isVanillaIngredient(baseIng)
                || additionOpt.stream().anyMatch(i -> !WishlistPlatform.isVanillaIngredient(i)))
            return blocked("Custom smithing trim ingredient requires a semantic handler");
        List<ItemStack> templates = templateOpt.map(NativeRecipeInterpreter::usable).orElse(List.of(ItemStack.EMPTY));
        List<ItemStack> bases = usable(baseIng);
        List<ItemStack> additions = additionOpt.map(NativeRecipeInterpreter::usable).orElse(List.of(ItemStack.EMPTY));
        for (ItemStack template : templates) {
            for (ItemStack originalBase : bases) {
                if (originalBase.getItem() != requested.getItem()) continue;
                ItemStack base = originalBase.copy();
                base.applyComponents(requested.getComponentsPatch());
                base.remove(net.minecraft.core.component.DataComponents.TRIM);
                for (ItemStack addition : additions) {
                    SmithingRecipeInput container = new SmithingRecipeInput(template, base, addition);
                    ItemStack produced = recipe.assemble(container);
                    if (produced.isEmpty() || !matchesRequestedTarget(requested, produced, request.registryAccess())) continue;
                    if (WishlistPlatform.hasCraftingRemainingItem(template)
                            || WishlistPlatform.hasCraftingRemainingItem(base)
                            || WishlistPlatform.hasCraftingRemainingItem(addition))
                        return blocked("Crafting remainder consumption requires a semantic handler");
                    var plan = ExpansionPlan.builder(requested, 1)
                            .addOutput(OutputOption.of(requested, 1, 1));
                    if (!template.isEmpty()) plan.addItem(ItemRequirement.of(List.of(template), 1));
                    plan.addItem(ItemRequirement.of(List.of(base), 1));
                    if (!addition.isEmpty()) plan.addItem(ItemRequirement.of(List.of(addition), 1));
                    return RecipeExpansionDecision.resolved(plan.build());
                }
            }
        }
        return blocked("No smithing trim combination produces the requested target");
    }

    private static List<ItemStack> usable(Ingredient ingredient) {
        return ingredient.items().map(ItemStack::new).filter(stack -> !stack.isEmpty()).toList();
    }

    private static boolean matchesRequestedTarget(ItemStack requested, ItemStack actual, net.minecraft.core.RegistryAccess registries) {
        if (requested.isEmpty() || actual.isEmpty() || requested.getItem() != actual.getItem()) return false;
        return ItemSemantics.matches(requested, actual, registries);
    }

    private static RecipeExpansionDecision blocked(String message) {
        return RecipeExpansionDecision.blocked(ExpansionProblem.of(
                Identifier.tryParse("wishlist:unsupported_native_semantics"), message));
    }
}
