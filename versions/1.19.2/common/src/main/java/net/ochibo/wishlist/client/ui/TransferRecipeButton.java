package net.ochibo.wishlist.client.ui;

import net.minecraft.ChatFormatting;
import com.mojang.blaze3d.vertex.PoseStack;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.network.chat.Component;
import net.ochibo.wishlist.client.WishlistClient;
import net.ochibo.wishlist.core.model.RecipeKey;

/** Twelve-pixel recipe transfer button from Wishlist's widget atlas. */
public final class TransferRecipeButton extends LegacyButton {
    private final RecipeKey recipeKey;

    public TransferRecipeButton(int x, int y, boolean ready, RecipeKey recipeKey, OnPress onPress) {
        super(x, y, 12, 12, Component.empty(), onPress);
        this.recipeKey = recipeKey;
        active = ready;
        setTooltip(ready
                ? Component.translatable("screen.wishlist.transfer_recipe")
                : Component.translatable("screen.wishlist.transfer_missing").withStyle(ChatFormatting.GRAY));
    }

    @Override
    public void renderButton(PoseStack graphics, int mouseX, int mouseY, float partialTick) {
        if (!active && isHovered) setTooltip(Screen.hasShiftDown()
                ? TransferMissingTooltip.describe(recipeKey)
                : Component.translatable("screen.wishlist.transfer_missing_shift").withStyle(ChatFormatting.GRAY));
        int v = 64 + (!active ? 24 : isHovered ? 12 : 0);
        LegacyGui.blit(graphics, WishlistClient.WIDGETS, x, y, 12, 12,
                32, v, 12, 12, 256, 256);
    }
}
