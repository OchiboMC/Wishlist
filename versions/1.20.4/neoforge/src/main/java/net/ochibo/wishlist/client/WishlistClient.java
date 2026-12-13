package net.ochibo.wishlist.client;

import com.mojang.blaze3d.platform.InputConstants;
import net.minecraft.resources.ResourceLocation;
import net.ochibo.wishlist.WishlistMod;
import net.ochibo.wishlist.client.integration.RecipeOverlayEvents;
import net.ochibo.wishlist.client.integration.RecipeViewerRouter;
import net.ochibo.wishlist.client.integration.HoveredItemAddShortcut;
import net.ochibo.wishlist.client.ui.WishlistConfigScreen;
import net.ochibo.wishlist.client.ui.WishlistScreen;
import net.minecraft.client.KeyMapping;
import net.minecraft.client.Minecraft;
import net.neoforged.neoforge.client.event.ClientPlayerNetworkEvent;
import net.neoforged.neoforge.client.event.RegisterKeyMappingsEvent;
import net.neoforged.neoforge.client.event.ScreenEvent;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.event.TagsUpdatedEvent;
import net.neoforged.neoforge.event.TickEvent;
import net.neoforged.neoforge.event.entity.player.PlayerEvent;
import net.neoforged.fml.event.lifecycle.FMLClientSetupEvent;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.bus.api.SubscribeEvent;
import org.lwjgl.glfw.GLFW;
import net.ochibo.wishlist.internal.recipe.ClientRecipeExpansion;

public final class WishlistClient {
    private static final KeyMapping OPEN = new KeyMapping(
            "key.wishlist.open", InputConstants.Type.KEYSYM, GLFW.GLFW_KEY_O, "key.categories.wishlist");
    private static final KeyMapping HIGHLIGHT_CONTAINER = new KeyMapping(
            "key.wishlist.highlight_container", InputConstants.Type.KEYSYM, GLFW.GLFW_KEY_H, "key.categories.wishlist");
    private static final KeyMapping ADD_HOVERED = new KeyMapping(
            "key.wishlist.add_hovered", InputConstants.Type.KEYSYM, GLFW.GLFW_KEY_T, "key.categories.wishlist");

    public static final ResourceLocation WIDGETS = WishlistMod.id("textures/gui/widgets.png");

    public static net.minecraft.network.chat.Component highlightKeyName() {
        return HIGHLIGHT_CONTAINER.getTranslatedKeyMessage();
    }

    public static net.minecraft.network.chat.Component addHoveredKeyName() {
        return ADD_HOVERED.getTranslatedKeyMessage();
    }

    private WishlistClient() {}

    public static void register(IEventBus modBus) {
        net.neoforged.fml.ModLoadingContext.get().registerExtensionPoint(
                net.neoforged.neoforge.client.ConfigScreenHandler.ConfigScreenFactory.class,
                () -> new net.neoforged.neoforge.client.ConfigScreenHandler.ConfigScreenFactory(
                        (client, parent) -> new WishlistConfigScreen(parent)));
        modBus.addListener(WishlistClient::clientSetup);
        modBus.addListener(WishlistClient::registerKeys);
        modBus.addListener(WishlistHudOverlay::register);
        NeoForge.EVENT_BUS.register(new ClientEvents());
        NeoForge.EVENT_BUS.register(new RecipeOverlayEvents());
        NeoForge.EVENT_BUS.register(new ContainerHighlightOverlay(HIGHLIGHT_CONTAINER));
        NeoForge.EVENT_BUS.register(new WishlistContainerButton());
        NeoForge.EVENT_BUS.register(new IndependentUiEvents());
    }

    private static void clientSetup(FMLClientSetupEvent event) {
        event.enqueueWork(() -> {
            if (WishlistMod.isLoaded("emi")) NeoForge.EVENT_BUS.register(
                    new net.ochibo.wishlist.client.integration.emi.EmiRecipeOverlayFallback());
        });
    }

    private static void registerKeys(RegisterKeyMappingsEvent event) {
        event.register(OPEN);
        event.register(HIGHLIGHT_CONTAINER);
        event.register(ADD_HOVERED);
    }

    private static final class ClientEvents {
        private boolean recipeHandlersRegistered;

        @SubscribeEvent(priority = net.neoforged.bus.api.EventPriority.HIGHEST)
        public void prepareRecipeHandlers(TickEvent.ClientTickEvent event) {
            if (event.phase != TickEvent.Phase.START || recipeHandlersRegistered) return;
            // Forge starts its game bus after client setup. All mods can now
            // receive the public registration before gameplay needs the engine.
            recipeHandlersRegistered = true;
            ClientRecipeExpansion.registerHandlers();
        }

        @SubscribeEvent
        public void addHovered(ScreenEvent.KeyPressed.Pre event) {
            if (!ADD_HOVERED.isActiveAndMatches(InputConstants.getKey(event.getKeyCode(), event.getScanCode()))) return;
            var screen = event.getScreen();
            var hovered = RecipeViewerRouter.hoveredViewerItem(screen);
            if (hovered.isEmpty() && screen instanceof net.minecraft.client.gui.screens.inventory.AbstractContainerScreen<?> container) {
                var slot = container.getSlotUnderMouse();
                if (slot != null && slot.isActive()) hovered = slot.getItem();
            }
            if (HoveredItemAddShortcut.handle(screen, hovered,
                    net.minecraft.client.gui.screens.Screen.hasShiftDown())) event.setCanceled(true);
        }

        @SubscribeEvent
        public void itemCrafted(PlayerEvent.ItemCraftedEvent event) {
            Minecraft mc = Minecraft.getInstance();
            if (mc.player == null || event.getEntity() != mc.player || !event.getEntity().level().isClientSide()) return;
            ShiftCraftTracker.crafted(event.getCrafting(), event.getCrafting().getCount());
        }

        @SubscribeEvent
        public void mousePressed(ScreenEvent.MouseButtonPressed.Pre event) {
            if (event.getScreen() instanceof net.minecraft.client.gui.screens.inventory.AbstractContainerScreen<?> screen) {
                ShiftCraftTracker.mousePressed(screen, screen.getSlotUnderMouse(), event.getButton());
            }
        }

        @SubscribeEvent
        public void clientTick(TickEvent.ClientTickEvent event) {
            if (event.phase != TickEvent.Phase.END) return;
            Minecraft mc = Minecraft.getInstance();
            if (mc.player == null || mc.level == null) return;
            ShiftCraftTracker.tick();
            while (OPEN.consumeClick()) mc.setScreen(new WishlistScreen(mc.screen));
        }

        @SubscribeEvent
        public void loggingOut(ClientPlayerNetworkEvent.LoggingOut event) {
            ClientWorkspaceController.get().invalidate();
            ShiftCraftTracker.clear();
            RecipeViewerRouter.clearSelectionReturnScreen();
        }

        @SubscribeEvent
        public void tagsUpdated(TagsUpdatedEvent event) {
            Minecraft mc = Minecraft.getInstance();
            if (mc.level == null) return;
            mc.tell(() -> ClientWorkspaceController.get().refreshResources());
        }
    }
}
