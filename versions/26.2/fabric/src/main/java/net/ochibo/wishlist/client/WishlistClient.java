package net.ochibo.wishlist.client;

import com.mojang.blaze3d.platform.InputConstants;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents;
import net.fabricmc.fabric.api.client.keymapping.v1.KeyMappingHelper;
import net.fabricmc.fabric.api.client.networking.v1.ClientPlayConnectionEvents;
import net.fabricmc.fabric.api.client.rendering.v1.hud.HudElementRegistry;
import net.fabricmc.fabric.api.client.screen.v1.ScreenEvents;
import net.fabricmc.fabric.api.client.screen.v1.ScreenKeyboardEvents;
import net.fabricmc.fabric.api.client.screen.v1.ScreenMouseEvents;
import net.minecraft.client.KeyMapping;
import net.minecraft.client.Minecraft;
import net.minecraft.client.input.KeyEvent;
import net.minecraft.resources.Identifier;
import net.ochibo.wishlist.WishlistMod;
import net.ochibo.wishlist.client.integration.RecipeOverlayEvents;
import net.ochibo.wishlist.client.integration.RecipeViewerRouter;
import net.ochibo.wishlist.client.integration.HoveredItemAddShortcut;
import net.ochibo.wishlist.client.mixin.ContainerScreenAccessor;
import net.ochibo.wishlist.client.ui.WishlistScreen;
import net.ochibo.wishlist.client.ui.independent.IndependentUIRenderer;
import net.ochibo.wishlist.internal.recipe.ClientRecipeExpansion;
import org.lwjgl.glfw.GLFW;

public final class WishlistClient {
    public static final Identifier WIDGETS = WishlistMod.id("textures/gui/widgets.png");

    public static net.minecraft.network.chat.Component highlightKeyName() {
        return HIGHLIGHT_CONTAINER.getTranslatedKeyMessage();
    }

    public static net.minecraft.network.chat.Component addHoveredKeyName() {
        return ADD_HOVERED.getTranslatedKeyMessage();
    }

    private static final KeyMapping.Category CATEGORY = KeyMapping.Category.register(WishlistMod.id("wishlist"));
    private static final KeyMapping OPEN = new KeyMapping(
            "key.wishlist.open", InputConstants.Type.KEYSYM, GLFW.GLFW_KEY_O, CATEGORY);
    private static final KeyMapping HIGHLIGHT_CONTAINER = new KeyMapping(
            "key.wishlist.highlight_container", InputConstants.Type.KEYSYM, GLFW.GLFW_KEY_H, CATEGORY);
    private static final KeyMapping ADD_HOVERED = new KeyMapping(
            "key.wishlist.add_hovered", InputConstants.Type.KEYSYM, GLFW.GLFW_KEY_T, CATEGORY);
    private static final ContainerHighlightOverlay HIGHLIGHT = new ContainerHighlightOverlay(HIGHLIGHT_CONTAINER);

    private WishlistClient() {}

    public static void register() {
        KeyMappingHelper.registerKeyMapping(OPEN);
        KeyMappingHelper.registerKeyMapping(HIGHLIGHT_CONTAINER);
        KeyMappingHelper.registerKeyMapping(ADD_HOVERED);
        ClientRecipeExpansion.registerHandlers();

        HudElementRegistry.addLast(WishlistMod.id("wishlist_materials"), (graphics, deltaTracker) -> WishlistHudOverlay.render(graphics));
        HudElementRegistry.addLast(WishlistMod.id("independent_ui"), (graphics, deltaTracker) -> {
            if (Minecraft.getInstance().gui.screen() == null) {
                IndependentUIRenderer.render(graphics, deltaTracker.getGameTimeDeltaPartialTick(false));
            }
        });
        ClientTickEvents.END_CLIENT_TICK.register(WishlistClient::tick);
        ClientPlayConnectionEvents.DISCONNECT.register((handler, client) -> {
            ClientWorkspaceController.get().invalidate();
            ShiftCraftTracker.clear();
            RecipeViewerRouter.clearSelectionReturnScreen();
            RecipeViewerRouter.clearIconReturnScreen();
        });
        ClientPlayConnectionEvents.JOIN.register((handler, sender, client) ->
                client.execute(() -> ClientWorkspaceController.get().refreshResources()));

        HIGHLIGHT.register();
        ScreenEvents.AFTER_INIT.register((client, screen, width, height) -> {
            ScreenEvents.beforeExtract(screen).register((current, graphics, mouseX, mouseY, delta) ->
                    RecipeOverlayEvents.renderPre(current));
            ScreenEvents.afterExtract(screen).register((current, graphics, mouseX, mouseY, delta) -> {
                RecipeOverlayEvents.render(current, graphics, mouseX, mouseY);
                WishlistContainerButton.render(current, graphics, mouseX, mouseY);
                IndependentUIRenderer.render(graphics, delta);
            });
            ScreenMouseEvents.allowMouseClick(screen).register((current, mouseEvent) -> {
                if (WishlistContainerButton.mousePressed(current, mouseEvent.x(), mouseEvent.y(), mouseEvent.button())) return false;
                if (RecipeOverlayEvents.mousePressed(current, mouseEvent.x(), mouseEvent.y(), mouseEvent.button())) return false;
                if (current instanceof net.minecraft.client.gui.screens.inventory.AbstractContainerScreen<?>) {
                    ShiftCraftTracker.mousePressed(current,
                            ((ContainerScreenAccessor) current).wishlist$getHoveredSlot(), mouseEvent.button());
                }
                return true;
            });
            ScreenKeyboardEvents.allowKeyPress(screen).register((current, keyEvent) -> {
                if (HIGHLIGHT.keyPressed(current, keyEvent)) return false;
                return !addHovered(current, keyEvent);
            });
            ScreenKeyboardEvents.allowKeyRelease(screen).register((current, keyEvent) ->
                    !HIGHLIGHT.keyReleased(keyEvent));
        });
    }

    private static void tick(Minecraft mc) {
        if (mc.player == null || mc.level == null) return;
        ShiftCraftTracker.tick();
        while (OPEN.consumeClick()) mc.gui.setScreen(new WishlistScreen(mc.gui.screen()));
    }

    private static boolean addHovered(net.minecraft.client.gui.screens.Screen screen, KeyEvent keyEvent) {
        if (!ADD_HOVERED.matches(keyEvent)) return false;
        var hovered = RecipeViewerRouter.hoveredViewerItem(screen);
        if (hovered.isEmpty() && screen instanceof net.minecraft.client.gui.screens.inventory.AbstractContainerScreen<?>) {
            var slot = ((ContainerScreenAccessor) screen).wishlist$getHoveredSlot();
            if (slot != null && slot.isActive()) hovered = slot.getItem();
        }
        return HoveredItemAddShortcut.handle(screen, hovered,
                Minecraft.getInstance().hasShiftDown());
    }

    public static ContainerHighlightOverlay highlight() {
        return HIGHLIGHT;
    }

}
