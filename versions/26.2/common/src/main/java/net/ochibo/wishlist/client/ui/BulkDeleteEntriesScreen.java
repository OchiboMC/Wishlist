package net.ochibo.wishlist.client.ui;

import java.util.Set;
import java.util.UUID;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.network.chat.Component;
import net.ochibo.wishlist.client.ClientWorkspaceController;

/** Confirms removal of all selected root targets. */
public final class BulkDeleteEntriesScreen extends WishlistBaseScreen {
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
        addRenderableWidget(Button.builder(Component.translatable("screen.wishlist.delete_confirm_button"), b -> {
            ClientWorkspaceController.get().removeEntries(ids);
            afterDelete.run();
            Minecraft.getInstance().gui.setScreen(parent);
        }).bounds(cx - 100, height / 2 + 12, 96, 20).build());
        addRenderableWidget(Button.builder(Component.translatable("screen.wishlist.cancel"), b -> onClose())
                .bounds(cx + 4, height / 2 + 12, 96, 20).build());
    }

    @Override public void extractRenderState(GuiGraphicsExtractor graphics, int mouseX, int mouseY, float partialTick) {
        renderScreenBackground(graphics, mouseX, mouseY, partialTick);
        graphics.centeredText(font, title, width / 2, height / 2 - 36, 0xFFFFFF);
        graphics.centeredText(font, Component.translatable("screen.wishlist.bulk_delete_confirm", ids.size()),
                width / 2, height / 2 - 16, 0xFFAAAA);
        super.extractRenderState(graphics, mouseX, mouseY, partialTick);
    }

    @Override public void onClose() { Minecraft.getInstance().gui.setScreen(parent); }
}
