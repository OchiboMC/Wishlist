package net.ochibo.wishlist.client.ui;

import net.minecraft.client.gui.GuiComponent;

import net.ochibo.wishlist.client.ClientWorkspaceController;
import net.minecraft.client.Minecraft;
import com.mojang.blaze3d.vertex.PoseStack;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.network.chat.Component;

import java.util.UUID;

public final class DeleteWishlistScreen extends Screen {
    private final Screen parent;
    private final UUID wishlistId;
    private final String wishlistName;

    public DeleteWishlistScreen(Screen parent, UUID wishlistId, String wishlistName) {
        super(Component.translatable("screen.wishlist.delete_title"));
        this.parent = parent;
        this.wishlistId = wishlistId;
        this.wishlistName = wishlistName;
    }

    @Override
    protected void init() {
        int cx = width / 2;
        addRenderableWidget(new LegacyButton(cx - 100, height / 2 + 12, 96, 20,
                Component.translatable("screen.wishlist.delete_confirm_button"), b -> delete()));
        addRenderableWidget(new LegacyButton(cx + 4, height / 2 + 12, 96, 20,
                Component.translatable("screen.wishlist.cancel"), b -> onClose()));
    }

    private void delete() {
        ClientWorkspaceController.get().deleteWishlist(wishlistId);
        Minecraft.getInstance().setScreen(parent);
    }

    @Override
    public void render(PoseStack graphics, int mouseX, int mouseY, float partialTick) {
        renderBackground(graphics);
        GuiComponent.drawCenteredString(graphics, font, title, width / 2, height / 2 - 36, 0xFFFFFF);
        GuiComponent.drawCenteredString(graphics, font, Component.translatable("screen.wishlist.delete_confirm", Component.literal(wishlistName)), width / 2, height / 2 - 16, 0xFFAAAA);
        super.render(graphics, mouseX, mouseY, partialTick);
    }

    @Override
    public void onClose() {
        Minecraft.getInstance().setScreen(parent);
    }
}
