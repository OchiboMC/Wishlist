package net.ochibo.wishlist.client.ui;

import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.network.chat.Component;

/** Screens draw the background explicitly before their custom content. */
abstract class WishlistBaseScreen extends Screen {
    protected WishlistBaseScreen(Component title) {
        super(title);
    }

    protected final void renderScreenBackground(GuiGraphicsExtractor graphics, int mouseX, int mouseY, float partialTick) {
        super.extractBackground(graphics, mouseX, mouseY, partialTick);
    }

    @Override
    public final void extractBackground(GuiGraphicsExtractor graphics, int mouseX, int mouseY, float partialTick) {
        // Screen.extractRenderState calls this after custom content.
        // The background has already been drawn by renderScreenBackground.
    }
}
