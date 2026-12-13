package net.ochibo.wishlist.client;

import net.minecraft.world.Container;
import net.minecraft.world.inventory.CraftingContainer;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.crafting.MapExtendingRecipe;
import net.minecraft.world.item.crafting.RecipeType;
import net.minecraft.world.level.Level;

/** Loader craft events run after MapItem changes its output identity. */
public final class CraftProgressIdentity {
    private CraftProgressIdentity() {}

    public static ItemStack beforePostProcessing(ItemStack crafted, Container input, Level level) {
        if (!crafted.is(Items.FILLED_MAP) || !(input instanceof CraftingContainer crafting)) return crafted;
        var grid = crafting.asCraftInput();
        var server = level.getServer();
        if (server != null) {
            var match = server.getRecipeManager().getRecipeFor(RecipeType.CRAFTING, grid, level);
            if (match.isPresent() && match.get().value().getClass() == MapExtendingRecipe.class)
                return match.get().value().assemble(grid, level.registryAccess()).copyWithCount(crafted.getCount());
        }
        return crafted;
    }
}
