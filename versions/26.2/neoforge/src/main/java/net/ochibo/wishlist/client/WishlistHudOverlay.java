package net.ochibo.wishlist.client;

import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.neoforged.neoforge.client.event.RegisterGuiLayersEvent;
import net.minecraft.client.DeltaTracker;
import net.ochibo.wishlist.client.config.WishlistClientConfig;
import net.ochibo.wishlist.client.ui.independent.IndependentUIRenderer;

public final class WishlistHudOverlay {
    private WishlistHudOverlay() {}

    public static void register(RegisterGuiLayersEvent event) {
        event.registerAboveAll(net.ochibo.wishlist.WishlistMod.id("wishlist_materials"), WishlistHudOverlay::render);
        event.registerAboveAll(net.ochibo.wishlist.WishlistMod.id("independent_ui"), (graphics, deltaTracker) -> {
            if (Minecraft.getInstance().gui.screen() == null) {
                IndependentUIRenderer.render(graphics, deltaTracker.getGameTimeDeltaPartialTick(false));
            }
        });
    }

    private static void render(GuiGraphicsExtractor graphics, DeltaTracker partialTick) {
        Minecraft mc = Minecraft.getInstance();
        if (!WishlistClientConfig.hudEnabled() || mc.gui.hud.isHidden()
                || mc.player == null || mc.level == null || mc.gui.screen() != null) return;
        HudMaterialPanel.Layout layout = HudMaterialPanel.layout(false);
        if (layout.rows().isEmpty() && layout.omission() == null) return;
        HudMaterialPanel.render(graphics, layout, HudMaterialPanel.bounds(layout,
                graphics.guiWidth(), graphics.guiHeight(), WishlistClientConfig.hudPositionX(),
                WishlistClientConfig.hudPositionY()));
    }
}
