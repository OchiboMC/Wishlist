package net.ochibo.wishlist.client;

import net.ochibo.wishlist.core.model.RecipeKey;
import net.ochibo.wishlist.core.model.ResolvedRecipe;
import net.ochibo.wishlist.core.model.ResourceIdentity;
import net.ochibo.wishlist.core.recipe.RecipeResolver;
import net.ochibo.wishlist.core.recipe.RecipeOutputIndex;
import net.minecraft.world.item.Item;
import net.ochibo.wishlist.internal.recipe.ClientRecipeExpansion;
import net.ochibo.wishlist.internal.recipe.ExpansionGraphAdapter;
import net.ochibo.wishlist.internal.recipe.NativeRecipeInterpreter;
import net.ochibo.wishlist.internal.recipe.RecipeExpansionEngine;
import net.ochibo.wishlist.spi.recipe.RecipeExpansionDecision;
import net.ochibo.wishlist.spi.recipe.RecipeExpansionRequest;
import net.minecraft.core.RegistryAccess;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.Identifier;
import net.minecraft.resources.ResourceKey;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.crafting.Recipe;
import net.minecraft.world.item.crafting.RecipeHolder;
import net.minecraft.world.item.crafting.RecipeManager;
import net.minecraft.world.item.crafting.SmithingTransformRecipe;
import net.minecraft.world.item.crafting.SmithingTrimRecipe;
import org.jspecify.annotations.Nullable;

import java.util.ArrayList;
import java.util.List;
import java.util.Objects;
import java.util.Optional;

import static net.ochibo.wishlist.core.utils.StackResolver.stack;

/**
 * Recipe-manager resolver using typed semantic handlers first and exact vanilla
 * interpretation second. JEI remains a separate composite fallback.
 */
public final class MinecraftRecipeResolver implements RecipeResolver {
    private final @Nullable RecipeManager manager;
    private final RegistryAccess registryAccess;
    private RecipeOutputIndex<RecipeHolder<?>, Item> outputIndex;
    private final RecipeExpansionEngine semanticEngine;
    private final NativeRecipeInterpreter nativeInterpreter = new NativeRecipeInterpreter();
    private final net.ochibo.wishlist.internal.recipe.BrewingRecipeResolver brewing = new net.ochibo.wishlist.internal.recipe.BrewingRecipeResolver();

    public MinecraftRecipeResolver(@Nullable RecipeManager manager, RegistryAccess registryAccess) {
        this.manager = manager;
        this.registryAccess = Objects.requireNonNull(registryAccess, "registryAccess");
        this.semanticEngine = ClientRecipeExpansion.newEngine();
    }

    @Override
    public Optional<ResolvedRecipe> findByKey(RecipeKey key) {
        if (key.id().startsWith("wishlist:brewing/")) return brewing.findByKey(key);
        if (manager == null) return Optional.empty();
        Identifier id = Identifier.tryParse(key.id());
        if (id == null) return Optional.empty();
        return manager.byKey(ResourceKey.create(Registries.RECIPE, id)).map(this::convert);
    }

    @Override
    public Optional<ResolvedRecipe> findByKey(RecipeKey key, String targetItemId) {
        if (key.id().startsWith("wishlist:brewing/")) return brewing.findByKey(key, targetItemId);
        if (manager == null) return Optional.empty();
        Identifier id = Identifier.tryParse(key.id());
        if (id == null) return Optional.empty();
        ItemStack target = stack(targetItemId);
        if (target.isEmpty()) return findByKey(key);
        return manager.byKey(ResourceKey.create(Registries.RECIPE, id)).map(recipe -> convert(recipe, target));
    }

    @Override
    public List<ResolvedRecipe> findForOutput(String itemId) {
        return findForOutput(itemId, false);
    }

    @Override public boolean hasRecipeForOutput(String itemId) {
        return !findForOutput(itemId, true).isEmpty();
    }

    // Special recipes and registered handlers can produce a target other than
    // their preview stack. Keep those on the dynamic path.
    private Item fixedOutput(Recipe<?> recipe) {
        Class<?> type = recipe.getClass();
        if (semanticEngine.hasHandler(type)
                || type != net.minecraft.world.item.crafting.ShapedRecipe.class
                && type != net.minecraft.world.item.crafting.ShapelessRecipe.class
                && type != net.minecraft.world.item.crafting.SmeltingRecipe.class
                && type != net.minecraft.world.item.crafting.BlastingRecipe.class
                && type != net.minecraft.world.item.crafting.SmokingRecipe.class
                && type != net.minecraft.world.item.crafting.CampfireCookingRecipe.class
                && type != net.minecraft.world.item.crafting.StonecutterRecipe.class) return null;
        ItemStack output = NativeRecipeInterpreter.primaryResult(recipe, registryAccess);
        return output.isEmpty() ? null : output.getItem();
    }

    private List<ResolvedRecipe> findForOutput(String itemId, boolean firstOnly) {
        ItemStack target = stack(itemId);
        if (target.isEmpty()) return List.of();
        List<ResolvedRecipe> result = new ArrayList<>(brewing.findForOutput(itemId));
        if (firstOnly && !result.isEmpty() || manager == null) return List.copyOf(result);
        if (outputIndex == null) {
            outputIndex = new RecipeOutputIndex<>(manager.getRecipes(), r -> r.id().identifier().toString(),
                    r -> fixedOutput(r.value()));
        }
        for (RecipeHolder<?> holder : outputIndex.candidates(target.getItem())) {
            Recipe<?> recipe = holder.value();
            RecipeExpansionRequest<?> request = request(holder, target);
            RecipeExpansionDecision semantic = semanticEngine.expand(request);
            if (semantic.kind() != RecipeExpansionDecision.Kind.DECLINE) {
                ResolvedRecipe converted = ExpansionGraphAdapter.adapt(
                        new RecipeKey(holder.id().identifier().toString()), target, semantic);
                if (ResourceIdentity.matches(itemId, converted.outputItemId())) {
                    result.add(converted);
                    if (firstOnly) return List.copyOf(result);
                }
                continue;
            }

            // Do not invoke exact-native semantics for every unrelated recipe.
            // This prefilter prevents a wrong-target semantic rejection from
            // becoming a false candidate for the requested output.
            ItemStack nativeOutput = NativeRecipeInterpreter.primaryResult(recipe, registryAccess);
            if (!matchesItemTarget(target, nativeOutput)
                    && !(recipe.getClass() == SmithingTransformRecipe.class
                    && !nativeOutput.isEmpty() && target.getItem() == nativeOutput.getItem())
                    && !new net.ochibo.wishlist.internal.recipe.SpecialCraftingInterpreter().accepts(recipe, target)
                    && !(recipe.getClass() == SmithingTrimRecipe.class
                    && target.has(net.minecraft.core.component.DataComponents.TRIM)
                    && ((SmithingTrimRecipe) recipe).baseIngredient().test(target))) continue;
            RecipeExpansionDecision nativeDecision = nativeInterpreter.expand(request);
            if (nativeDecision.kind() == RecipeExpansionDecision.Kind.DECLINE) continue;
            // A trim recipe only produces its own pattern/material combination.
            // A failed inverse match must not masquerade as a candidate for every
            // other trim (or for untrimmed armor).
            if (recipe.getClass() == SmithingTrimRecipe.class
                    && nativeDecision.kind() != RecipeExpansionDecision.Kind.RESOLVED) continue;
            ResolvedRecipe converted = ExpansionGraphAdapter.adapt(
                    new RecipeKey(holder.id().identifier().toString()), target, nativeDecision);
            if (ResourceIdentity.matches(itemId, converted.outputItemId())) {
                result.add(converted);
                if (firstOnly) return List.copyOf(result);
            }
        }
        return List.copyOf(result);
    }

    @Override public boolean isAuthoritativeForOutput(String itemId) {
        return brewing.isAuthoritativeForOutput(itemId);
    }

    public ResolvedRecipe convert(RecipeHolder<?> holder) {
        Recipe<?> recipe = holder.value();
        Objects.requireNonNull(recipe, "recipe");
        ItemStack target = NativeRecipeInterpreter.primaryResult(recipe, registryAccess);
        if (target.isEmpty()) {
            RecipeKey key = new RecipeKey(holder.id().identifier().toString());
            return ResolvedRecipe.unsupported(key, "minecraft:air", 1,
                    "Recipe has no stable primary item output");
        }
        return convert(holder, target);
    }

    public ResolvedRecipe convert(RecipeHolder<?> holder, ItemStack target) {
        RecipeKey key = new RecipeKey(holder.id().identifier().toString());
        RecipeExpansionRequest<?> request = request(holder, target);
        RecipeExpansionDecision decision = semanticEngine.expand(request);
        if (decision.kind() == RecipeExpansionDecision.Kind.DECLINE) {
            decision = nativeInterpreter.expand(request);
        }
        return ExpansionGraphAdapter.adapt(key, target, decision);
    }

    public ResolvedRecipe convert(net.minecraft.world.item.crafting.display.RecipeDisplayEntry entry) {
        RecipeKey key = new RecipeKey("minecraft:recipe_display/" + entry.id().index());
        var context = new net.minecraft.util.context.ContextMap.Builder()
                .withParameter(net.minecraft.world.item.crafting.display.SlotDisplayContext.REGISTRIES, registryAccess)
                .create(net.minecraft.world.item.crafting.display.SlotDisplayContext.CONTEXT);
        var display = entry.display();
        ItemStack out = display.result().resolveForFirstStack(context);
        if (out.isEmpty()) {
            return ResolvedRecipe.unsupported(key, "minecraft:air", 1, "Recipe has no stable primary item output");
        }
        String outId = net.ochibo.wishlist.core.utils.StackResolver.id(out, registryAccess);
        long outCount = Math.max(1, out.getCount());
        List<net.minecraft.world.item.crafting.display.SlotDisplay> slots;
        if (display instanceof net.minecraft.world.item.crafting.display.ShapedCraftingRecipeDisplay shaped) {
            slots = shaped.ingredients();
        } else if (display instanceof net.minecraft.world.item.crafting.display.ShapelessCraftingRecipeDisplay shapeless) {
            slots = shapeless.ingredients();
        } else if (display instanceof net.minecraft.world.item.crafting.display.FurnaceRecipeDisplay furnace) {
            slots = List.of(furnace.ingredient());
        } else if (display instanceof net.minecraft.world.item.crafting.display.StonecutterRecipeDisplay stonecutter) {
            slots = List.of(stonecutter.input());
        } else if (display instanceof net.minecraft.world.item.crafting.display.SmithingRecipeDisplay smithing) {
            slots = List.of(smithing.template(), smithing.base(), smithing.addition());
        } else {
            return ResolvedRecipe.unsupported(key, outId, outCount, "Unsupported recipe display type");
        }
        List<net.ochibo.wishlist.core.model.IngredientChoice> inputs = new ArrayList<>();
        for (var slot : slots) {
            List<String> candidates = slot.resolveForStacks(context).stream()
                    .filter(stack -> !stack.isEmpty())
                    .map(stack -> net.ochibo.wishlist.core.utils.StackResolver.id(stack, registryAccess))
                    .distinct()
                    .sorted()
                    .toList();
            if (!candidates.isEmpty()) {
                inputs.add(new net.ochibo.wishlist.core.model.IngredientChoice(candidates.get(0), candidates, 1));
            }
        }
        return ResolvedRecipe.display(outId, outCount,
                net.ochibo.wishlist.core.recipe.RecipeIngredientAggregator.aggregate(inputs));
    }

    @SuppressWarnings({"rawtypes", "unchecked"})
    private RecipeExpansionRequest<?> request(RecipeHolder<?> holder, ItemStack target) {
        Recipe<?> recipe = holder.value();
        // Generic Recipe container type is irrelevant to interpretation; the
        // typed handler table re-casts only after checking the registered class.
        return RecipeExpansionRequest.of((Recipe) recipe, holder.id().identifier(), target, registryAccess);
    }

    private static boolean matchesItemTarget(ItemStack requested, ItemStack output) {
        if (requested.isEmpty() || output.isEmpty() || requested.getItem() != output.getItem()) return false;
        return net.ochibo.wishlist.internal.recipe.ItemSemantics.matches(requested, output);
    }
}
