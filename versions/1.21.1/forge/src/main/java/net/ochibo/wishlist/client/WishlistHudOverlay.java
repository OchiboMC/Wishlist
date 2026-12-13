package net.ochibo.wishlist.client;

import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.DeltaTracker;

import net.ochibo.wishlist.client.config.WishlistClientConfig;

public final class WishlistHudOverlay {
    private WishlistHudOverlay() {}

    private static boolean registered;

    public static void register() {
        if (!registered) {
            Minecraft.getInstance().gui.layers.add(WishlistHudOverlay::render);
            registered = true;
        }
    }

    private static void render(GuiGraphics graphics, DeltaTracker partialTick) {
        Minecraft mc = Minecraft.getInstance();
        if (!WishlistClientConfig.hudEnabled() || mc.options.hideGui
                || mc.player == null || mc.level == null || mc.screen != null) return;
        HudMaterialPanel.Layout layout = HudMaterialPanel.layout(false);
        if (layout.rows().isEmpty() && layout.omission() == null) return;
        HudMaterialPanel.render(graphics, layout, HudMaterialPanel.bounds(layout,
                graphics.guiWidth(), graphics.guiHeight(), WishlistClientConfig.hudPositionX(),
                WishlistClientConfig.hudPositionY()));
    }
}
