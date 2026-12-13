package net.ochibo.wishlist.client.ui;

import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.network.chat.Component;

/** Screens draw the background explicitly before their custom content. */
abstract class WishlistBaseScreen extends Screen {
    protected WishlistBaseScreen(Component title) {
        super(title);
    }

    protected final void renderScreenBackground(GuiGraphics graphics, int mouseX, int mouseY, float partialTick) {
        super.renderBackground(graphics, mouseX, mouseY, partialTick);
    }

    @Override
    public final void renderBackground(GuiGraphics graphics, int mouseX, int mouseY, float partialTick) {
        // Screen.render also calls this in 1.21.1, after our custom content.
        // The background has already been drawn by renderScreenBackground.
    }
}
