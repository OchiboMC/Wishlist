package net.ochibo.wishlist.client.ui;

import com.mojang.blaze3d.vertex.PoseStack;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.components.Button;
import net.minecraft.network.chat.Component;

/** Mutable tooltips for 1.19.2 buttons, including disabled transfer controls. */
class LegacyButton extends Button {
    private Component tooltip;

    LegacyButton(int x, int y, int width, int height, Component label, OnPress action) {
        super(x, y, width, height, label, action);
    }

    void setTooltip(Component tooltip) {
        this.tooltip = tooltip;
    }

    @Override
    public void render(PoseStack pose, int mouseX, int mouseY, float delta) {
        super.render(pose, mouseX, mouseY, delta);
        var screen = Minecraft.getInstance().screen;
        if (visible && isHovered && tooltip != null && screen != null) {
            screen.renderTooltip(pose, tooltip, mouseX, mouseY);
        }
    }
}
