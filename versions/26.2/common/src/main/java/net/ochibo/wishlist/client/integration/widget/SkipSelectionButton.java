package net.ochibo.wishlist.client.integration.widget;

import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.renderer.RenderPipelines;
import net.ochibo.wishlist.client.WishlistClient;

public final class SkipSelectionButton {

    private SkipSelectionButton() {}

    public static void draw(GuiGraphicsExtractor graphics, int x, int y, boolean hovered, boolean enabled){
        int yoffset = 0;
        if(hovered)yoffset = 12;
        if(!enabled)yoffset = 24;
        graphics.blit(RenderPipelines.GUI_TEXTURED, WishlistClient.WIDGETS, x, y, 0, 64 + yoffset, 12, 12, 256, 256);
    }

    public static void drawIcon(GuiGraphicsExtractor graphics, int x, int y){
        graphics.blit(RenderPipelines.GUI_TEXTURED, WishlistClient.WIDGETS, x, y, 16, 64, 12, 12, 256, 256);
    }
}
