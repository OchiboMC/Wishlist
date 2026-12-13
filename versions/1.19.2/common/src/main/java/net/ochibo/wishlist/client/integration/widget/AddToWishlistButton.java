package net.ochibo.wishlist.client.integration.widget;

import net.ochibo.wishlist.client.ui.LegacyGui;

import com.mojang.blaze3d.vertex.PoseStack;
import net.ochibo.wishlist.client.WishlistClient;

public final class AddToWishlistButton {

    private AddToWishlistButton() {}

    public static void draw(PoseStack graphics, int x, int y, boolean hovered, boolean enabled){
        int yoffset = 0;
        if(hovered)yoffset = 12;
        if(!enabled)yoffset = 24;
        LegacyGui.blit(graphics, WishlistClient.WIDGETS, x, y, 12, 12, 0, 16 + yoffset, 12, 12, 256, 256);
    }

    public static void drawIcon(PoseStack graphics, int x, int y){
        LegacyGui.blit(graphics, WishlistClient.WIDGETS, x, y, 12, 12, 16, 16, 12, 12, 256, 256);
    }
}
