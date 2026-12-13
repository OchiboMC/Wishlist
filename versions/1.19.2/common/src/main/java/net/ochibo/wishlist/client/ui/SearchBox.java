package net.ochibo.wishlist.client.ui;

import com.mojang.blaze3d.vertex.PoseStack;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.components.EditBox;
import net.minecraft.network.chat.Component;

/** Display a localized hint without inserting it into the search text. */
final class SearchBox extends EditBox {
    private final Font font;

    SearchBox(Font font, int x, int y, int width, int height, Component label) {
        super(font, x, y, width, height, label);
        this.font = font;
    }

    @Override
    public void renderButton(PoseStack pose, int mouseX, int mouseY, float delta) {
        super.renderButton(pose, mouseX, mouseY, delta);
        if (getValue().isEmpty() && !isFocused()) {
            font.draw(pose, getMessage(), x + 4, y + (height - 8) / 2, 0x888888);
        }
    }
}
