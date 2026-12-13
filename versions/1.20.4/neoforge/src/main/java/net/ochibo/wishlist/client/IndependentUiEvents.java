package net.ochibo.wishlist.client;

import net.neoforged.neoforge.event.TickEvent;
import net.neoforged.bus.api.EventPriority;
import net.neoforged.bus.api.SubscribeEvent;
import net.ochibo.wishlist.client.ui.independent.IndependentUIRenderer;

public final class IndependentUiEvents {
    @SubscribeEvent(priority = EventPriority.LOWEST)
    public void render(TickEvent.RenderTickEvent event) {
        if (event.phase == TickEvent.Phase.END) IndependentUIRenderer.render(event.renderTickTime);
    }
}
