package net.ochibo.wishlist.platform;

import net.fabricmc.loader.api.FabricLoader;
import net.minecraft.world.item.ItemStack;
import java.nio.file.Path;

public final class WishlistPlatform {
    private WishlistPlatform() {}

    public static boolean isVanillaIngredient(net.minecraft.world.item.crafting.Ingredient ingredient) {
        return ingredient.getClass() == net.minecraft.world.item.crafting.Ingredient.class;
    }

    public static Path configDirectory() {
        return FabricLoader.getInstance().getConfigDir();
    }

    public static boolean hasCraftingRemainingItem(ItemStack stack) {
        var remainder = stack.getItem().getCraftingRemainder();
        return remainder != null && !remainder.create().isEmpty();
    }

    public static ItemStack craftingRemainder(ItemStack stack) {
        var remainder = stack.getItem().getCraftingRemainder();
        return remainder == null ? ItemStack.EMPTY : remainder.create();
    }
}
