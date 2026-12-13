package net.ochibo.wishlist.client.ui;

import net.minecraft.client.gui.GuiComponent;

import net.ochibo.wishlist.client.ClientWorkspaceController;
import net.ochibo.wishlist.core.model.Wishlist;
import net.minecraft.client.Minecraft;
import com.mojang.blaze3d.vertex.PoseStack;
import net.minecraft.client.gui.components.EditBox;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.network.chat.Component;
import org.lwjgl.glfw.GLFW;

import java.util.UUID;

public final class RenameWishlistScreen extends Screen {
    private final Screen parent;
    private final UUID wishlistId;
    private EditBox name;

    public RenameWishlistScreen(Screen parent, UUID wishlistId) {
        super(Component.translatable("screen.wishlist.rename_title"));
        this.parent = parent;
        this.wishlistId = wishlistId;
    }

    @Override
    protected void init() {
        Wishlist wishlist = ClientWorkspaceController.get().workspace().find(wishlistId).orElse(null);
        if (wishlist == null) {
            Minecraft.getInstance().setScreen(parent);
            return;
        }
        int cx = width / 2;
        name = new EditBox(font, cx - 100, height / 2 - 28, 200, 20, Component.translatable("screen.wishlist.name"));
        name.setMaxLength(80);
        name.setValue(wishlist.name());
        addRenderableWidget(name);
        addRenderableWidget(new LegacyButton(cx - 100, height / 2 + 2, 96, 20,
                Component.translatable("screen.wishlist.save"), b -> save()));
        addRenderableWidget(new LegacyButton(cx + 4, height / 2 + 2, 96, 20,
                Component.translatable("screen.wishlist.cancel"), b -> onClose()));
        setInitialFocus(name);
    }

    private void save() {
        String value = name.getValue().trim();
        if (value.isEmpty()) return;
        ClientWorkspaceController.get().renameWishlist(wishlistId, value);
        Minecraft.getInstance().setScreen(parent);
    }

    @Override public boolean keyPressed(int keyCode, int scanCode, int modifiers) {
        if (keyCode == GLFW.GLFW_KEY_ENTER || keyCode == GLFW.GLFW_KEY_KP_ENTER) {
            save();
            return true;
        }
        return super.keyPressed(keyCode, scanCode, modifiers);
    }

    @Override
    public void render(PoseStack graphics, int mouseX, int mouseY, float partialTick) {
        renderBackground(graphics);
        GuiComponent.drawCenteredString(graphics, font, title, width / 2, height / 2 - 52, 0xFFFFFF);
        super.render(graphics, mouseX, mouseY, partialTick);
    }

    @Override
    public void onClose() {
        Minecraft.getInstance().setScreen(parent);
    }
}
