package net.ochibo.wishlist.client.ui;

import com.mojang.blaze3d.systems.RenderSystem;
import com.mojang.blaze3d.vertex.PoseStack;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiComponent;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.item.ItemStack;

/** Bridges scaled screen coordinates and the global rendering state used in 1.19.2. */
public final class LegacyGui {
    private LegacyGui() {}

    public static void drawString(PoseStack pose, Font font, String text, int x, int y, int color) {
        font.drawShadow(pose, text, x, y, color);
    }

    public static void drawString(PoseStack pose, Font font, String text, int x, int y, int color, boolean shadow) {
        if (shadow) font.drawShadow(pose, text, x, y, color);
        else font.draw(pose, text, x, y, color);
    }

    public static void drawString(PoseStack pose, Font font, Component text, int x, int y, int color, boolean shadow) {
        if (shadow) font.drawShadow(pose, text, x, y, color);
        else font.draw(pose, text, x, y, color);
    }

    public static void blit(PoseStack pose, ResourceLocation atlas, int x, int y, int w, int h,
                            int u, int v, int regionW, int regionH, int atlasW, int atlasH) {
        RenderSystem.setShaderTexture(0, atlas);
        RenderSystem.setShaderColor(1, 1, 1, 1);
        RenderSystem.enableBlend();
        RenderSystem.defaultBlendFunc();
        GuiComponent.blit(pose, x, y, w, h, u, v, regionW, regionH, atlasW, atlasH);
    }

    public static void renderItem(PoseStack pose, ItemStack stack, int x, int y) {
        // ItemRenderer reads the global model view, unlike text and texture rendering.
        PoseStack model = RenderSystem.getModelViewStack();
        model.pushPose();
        try {
            model.mulPoseMatrix(pose.last().pose());
            RenderSystem.applyModelViewMatrix();
            Minecraft.getInstance().getItemRenderer().renderAndDecorateItem(stack, x, y);
        } finally {
            model.popPose();
            RenderSystem.applyModelViewMatrix();
        }
    }

    static void enableScissor(int left, int top, int right, int bottom) {
        var window = Minecraft.getInstance().getWindow();
        double scale = window.getGuiScale();
        RenderSystem.enableScissor((int) (left * scale), window.getHeight() - (int) (bottom * scale),
                Math.max(0, (int) ((right - left) * scale)), Math.max(0, (int) ((bottom - top) * scale)));
    }
}
