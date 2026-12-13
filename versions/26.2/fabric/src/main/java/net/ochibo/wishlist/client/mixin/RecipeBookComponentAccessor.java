package net.ochibo.wishlist.client.mixin;

import net.minecraft.client.gui.screens.recipebook.GhostSlots;
import net.minecraft.client.gui.screens.recipebook.RecipeBookComponent;
import net.minecraft.client.gui.screens.recipebook.RecipeCollection;
import net.minecraft.world.item.crafting.display.RecipeDisplayId;
import org.jetbrains.annotations.Nullable;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.gen.Accessor;

@Mixin(RecipeBookComponent.class)
public interface RecipeBookComponentAccessor {
    @Accessor("ghostSlots") GhostSlots wishlist$getGhostSlots();
    @Accessor("lastRecipe") @Nullable RecipeDisplayId wishlist$getLastRecipe();
    @Accessor("lastRecipeCollection") @Nullable RecipeCollection wishlist$getLastRecipeCollection();
}
