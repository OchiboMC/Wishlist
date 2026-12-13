package net.ochibo.wishlist.client.ui;

import net.minecraft.client.gui.GuiComponent;

import java.util.Set;
import java.util.UUID;
import net.minecraft.client.Minecraft;
import com.mojang.blaze3d.vertex.PoseStack;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.network.chat.Component;
import net.ochibo.wishlist.client.ClientWorkspaceController;

/** Confirms removal of all selected root targets. */
public final class BulkDeleteEntriesScreen extends Screen {
    private final Screen parent;
    private final Set<UUID> ids;
    private final Runnable afterDelete;

    public BulkDeleteEntriesScreen(Screen parent, Set<UUID> ids, Runnable afterDelete) {
        super(Component.translatable("screen.wishlist.bulk_delete"));
        this.parent = parent;
        this.ids = Set.copyOf(ids);
        this.afterDelete = afterDelete;
    }

    @Override protected void init() {
        int cx = width / 2;
        addRenderableWidget(new LegacyButton(cx - 100, height / 2 + 12, 96, 20,
                Component.translatable("screen.wishlist.delete_confirm_button"), b -> {
            ClientWorkspaceController.get().removeEntries(ids);
            afterDelete.run();
            Minecraft.getInstance().setScreen(parent);
        }));
        addRenderableWidget(new LegacyButton(cx + 4, height / 2 + 12, 96, 20,
                Component.translatable("screen.wishlist.cancel"), b -> onClose()));
    }

    @Override public void render(PoseStack graphics, int mouseX, int mouseY, float partialTick) {
        renderBackground(graphics);
        GuiComponent.drawCenteredString(graphics, font, title, width / 2, height / 2 - 36, 0xFFFFFF);
        GuiComponent.drawCenteredString(graphics, font, Component.translatable("screen.wishlist.bulk_delete_confirm", ids.size()),
                width / 2, height / 2 - 16, 0xFFAAAA);
        super.render(graphics, mouseX, mouseY, partialTick);
    }

    @Override public void onClose() { Minecraft.getInstance().setScreen(parent); }
}
