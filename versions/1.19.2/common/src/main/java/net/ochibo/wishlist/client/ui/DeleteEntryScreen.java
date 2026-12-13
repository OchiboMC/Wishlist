package net.ochibo.wishlist.client.ui;

import net.minecraft.client.gui.GuiComponent;

import java.util.UUID;
import net.minecraft.client.Minecraft;
import com.mojang.blaze3d.vertex.PoseStack;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.network.chat.Component;
import net.ochibo.wishlist.client.ClientWorkspaceController;

/** Confirmation before deleting a root target and its progress. */
public final class DeleteEntryScreen extends Screen {
    private final Screen parent;
    private final UUID wishlistId;
    private final UUID entryId;
    private final Component itemName;

    public DeleteEntryScreen(Screen parent, UUID wishlistId, UUID entryId, Component itemName) {
        super(Component.translatable("screen.wishlist.delete_entry_title"));
        this.parent = parent;
        this.wishlistId = wishlistId;
        this.entryId = entryId;
        this.itemName = itemName;
    }

    @Override protected void init() {
        int cx = width / 2;
        addRenderableWidget(new LegacyButton(cx - 100, height / 2 + 12, 96, 20,
                Component.translatable("screen.wishlist.delete_confirm_button"), b -> {
            ClientWorkspaceController.get().removeEntry(wishlistId, entryId);
            Minecraft.getInstance().setScreen(parent);
        }));
        addRenderableWidget(new LegacyButton(cx + 4, height / 2 + 12, 96, 20,
                Component.translatable("screen.wishlist.cancel"), b -> onClose()));
    }

    @Override public void render(PoseStack graphics, int mouseX, int mouseY, float partialTick) {
        renderBackground(graphics);
        GuiComponent.drawCenteredString(graphics, font, title, width / 2, height / 2 - 36, 0xFFFFFF);
        GuiComponent.drawCenteredString(graphics, font, Component.translatable("screen.wishlist.delete_entry_confirm", itemName),
                width / 2, height / 2 - 16, 0xFFAAAA);
        super.render(graphics, mouseX, mouseY, partialTick);
    }

    @Override public void onClose() { Minecraft.getInstance().setScreen(parent); }
}
