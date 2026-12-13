package net.ochibo.wishlist.client.ui.independent;

import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.screens.Screen;

/** Loader hooks call this on the deferred GUI layer above normal HUD/Screen elements. */
public final class IndependentUIRenderer {
    private IndependentUIRenderer() {}

    public static void render(GuiGraphicsExtractor graphics, float partialTick) {
        IndependentUIManager manager = IndependentUIManager.getInstance();
        if (!manager.hasVisibleUi() || graphics == null) return;
        Minecraft mc = Minecraft.getInstance();
        var window = mc.getWindow();
        int width = window.getGuiScaledWidth(), height = window.getGuiScaledHeight();
        if (width <= 0 || height <= 0 || window.getScreenWidth() <= 0 || window.getScreenHeight() <= 0) return;
        int mouseX = (int) (mc.mouseHandler.xpos() * width / window.getScreenWidth());
        int mouseY = (int) (mc.mouseHandler.ypos() * height / window.getScreenHeight());
        Screen screen = mc.gui.screen();
        graphics.nextStratum();
        manager.drawVisible(ui -> ui.render(graphics, screen, mouseX, mouseY, partialTick));
    }
}
