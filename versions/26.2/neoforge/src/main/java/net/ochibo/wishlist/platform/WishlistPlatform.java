package net.ochibo.wishlist.platform;

import net.neoforged.fml.loading.FMLPaths;
import net.minecraft.world.item.ItemStack;
import java.nio.file.Path;

public final class WishlistPlatform {
    private WishlistPlatform() {}

    public static boolean isVanillaIngredient(net.minecraft.world.item.crafting.Ingredient ingredient) {
        if (!ingredient.isCustom()) return true;
        var custom = ingredient.getCustomIngredient();
        return custom instanceof net.neoforged.neoforge.common.crafting.CompoundIngredient compound
                && compound.children().stream().allMatch(WishlistPlatform::isVanillaIngredient);
    }

    public static Path configDirectory() {
        return FMLPaths.CONFIGDIR.get();
    }

    public static boolean hasCraftingRemainingItem(ItemStack stack) {
        var remainder = stack.getCraftingRemainder();
        return remainder != null && !remainder.create().isEmpty();
    }

    public static ItemStack craftingRemainder(ItemStack stack) {
        var remainder = stack.getCraftingRemainder();
        return remainder == null ? ItemStack.EMPTY : remainder.create();
    }
}
