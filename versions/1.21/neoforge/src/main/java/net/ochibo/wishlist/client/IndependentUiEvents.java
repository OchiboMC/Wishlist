package net.ochibo.wishlist.client;

import net.neoforged.neoforge.client.event.RenderFrameEvent;
import net.neoforged.bus.api.EventPriority;
import net.neoforged.bus.api.SubscribeEvent;
import net.ochibo.wishlist.client.ui.independent.IndependentUIRenderer;

public final class IndependentUiEvents {
    @SubscribeEvent(priority = EventPriority.LOWEST)
    public void render(RenderFrameEvent.Post event) {
        IndependentUIRenderer.render(event.getPartialTick().getGameTimeDeltaPartialTick(false));
    }
}
