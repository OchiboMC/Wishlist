package net.ochibo.wishlist.client;

import net.neoforged.neoforge.client.event.ScreenEvent;
import net.neoforged.bus.api.EventPriority;
import net.neoforged.bus.api.SubscribeEvent;
import net.ochibo.wishlist.client.ui.independent.IndependentUIRenderer;

public final class IndependentUiEvents {
    @SubscribeEvent(priority = EventPriority.LOWEST)
    public void render(ScreenEvent.Render.Post event) {
        IndependentUIRenderer.render(event.getGuiGraphics(), event.getPartialTick());
    }
}
