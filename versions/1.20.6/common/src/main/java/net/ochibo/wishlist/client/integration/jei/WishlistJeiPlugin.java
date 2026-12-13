package net.ochibo.wishlist.client.integration.jei;

import java.util.ArrayList;
import java.util.Collection;
import java.util.List;
import java.util.Optional;
import mezz.jei.api.IModPlugin;
import mezz.jei.api.JeiPlugin;
import mezz.jei.api.constants.VanillaTypes;
import mezz.jei.api.gui.IRecipeLayoutDrawable;
import mezz.jei.api.gui.handlers.IGlobalGuiHandler;
import mezz.jei.api.recipe.RecipeIngredientRole;
import mezz.jei.api.recipe.RecipeType;
import mezz.jei.api.recipe.category.IRecipeCategory;
import mezz.jei.api.recipe.category.extensions.IRecipeCategoryDecorator;
import mezz.jei.api.registration.IAdvancedRegistration;
import mezz.jei.api.registration.IGuiHandlerRegistration;
import mezz.jei.api.runtime.IJeiRuntime;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.gui.screens.inventory.AbstractContainerScreen;
import net.minecraft.client.renderer.Rect2i;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.item.ItemStack;
import net.ochibo.wishlist.client.ClientWorkspaceController;
import net.ochibo.wishlist.client.integration.RecipeInteractionService;
import net.ochibo.wishlist.client.integration.RecipeViewerRouter;
import net.ochibo.wishlist.client.integration.widget.AddToWishlistButton;
import net.ochibo.wishlist.client.integration.widget.SkipSelectionButton;
import net.ochibo.wishlist.core.model.RecipeKey;
import net.ochibo.wishlist.core.model.ResolvedRecipe;
import net.ochibo.wishlist.core.recipe.RecipeResolver;
import org.joml.Vector4f;

/** JEI16 exposes category decorators rather than the later native button factory. */
@JeiPlugin
public final class WishlistJeiPlugin implements IModPlugin, RecipeViewerRouter.JeiBridge {
    private record Control(Optional<ResolvedRecipe> recipe, Rect2i star, Rect2i skip) {}
    private final List<Control> controls = new ArrayList<>();
    private final JeiButtonFrame buttonFrame = new JeiButtonFrame();
    private IJeiRuntime runtime;
    private JeiGenericRecipeResolver resolver;
    private Screen frameScreen;

    @Override public ResourceLocation getPluginUid() { return ResourceLocation.tryBuild("wishlist", "jei"); }

    @Override public void registerAdvanced(IAdvancedRegistration registration) {
        registration.getJeiHelpers().getAllRecipeTypes().forEach(type -> decorate(registration, type));
    }

    private <T> void decorate(IAdvancedRegistration registration, RecipeType<T> type) {
        registration.addRecipeCategoryDecorator(type, new IRecipeCategoryDecorator<T>() {
            @Override public void draw(T recipe, IRecipeCategory<T> category,
                    mezz.jei.api.gui.ingredient.IRecipeSlotsView slots, GuiGraphics graphics,
                    double mouseX, double mouseY) {
                drawControls(category, recipe, slots, graphics, mouseX, mouseY);
            }
        });
    }

    @Override public void registerGuiHandlers(IGuiHandlerRegistration registration) {
        registration.addGlobalGuiHandler(new IGlobalGuiHandler() {
            @Override public Collection<Rect2i> getGuiExtraAreas() {
                if (Minecraft.getInstance().screen != frameScreen) return List.of();
                return buttonFrame.reserve();
            }
        });
    }

    private <T> void drawControls(IRecipeCategory<T> category, T recipe,
            mezz.jei.api.gui.ingredient.IRecipeSlotsView slots, GuiGraphics graphics,
            double mouseX, double mouseY) {
        if (resolver == null || !isRecipesGui(frameScreen)) return;
        Optional<IRecipeLayoutDrawable<T>> layout = resolver.layoutFor(category, recipe);
        var transfer = transferArea(category, layout);
        int x = transfer.getX() + transfer.getWidth() + 2;
        int y = transfer.getY();
        var transform = graphics.pose().last().pose();
        if (new Vector4f(x + 12, y, 0, 1).mul(transform).x() > frameScreen.width) {
            x = transfer.getX();
            y -= 14;
        }
        String target = ClientWorkspaceController.get().pendingSelection()
                .map(ClientWorkspaceController.SelectionRequest::itemId).orElse("");
        Optional<ResolvedRecipe> resolved = resolver.resolveDisplayed(category, recipe, slots, target);
        var state = RecipeInteractionService.state(resolved);
        boolean skip = RecipeInteractionService.canSkipAutomaticSelection();
        var starArea = screenRect(transform, x, y);
        var skipArea = skip ? screenRect(transform, x, y - 14) : null;
        boolean starReserved = buttonFrame.offer(starArea);
        boolean skipReserved = skip && buttonFrame.offer(skipArea);
        // A new page/size/skip area becomes visible on the next frame, after
        // JEI has excluded it from the ingredient grid. Never keep stale input.
        if (!starReserved) return;
        boolean hovered = contains(x, y, mouseX, mouseY);
        AddToWishlistButton.draw(graphics, x, y, hovered, state.enabled());
        if (skipReserved) SkipSelectionButton.draw(graphics, x, y - 14, contains(x, y - 14, mouseX, mouseY), true);
        controls.add(new Control(resolved, starArea, skipReserved ? skipArea : null));
        // Category decorators cannot provide input callbacks in JEI16; the existing
        // loader Screen mouse event dispatches through these exact transformed bounds.
    }

    private static <T> Rect2i transferArea(IRecipeCategory<T> category, Optional<IRecipeLayoutDrawable<T>> layout) {
        // A focused category may not build an empty-focus layout. JEI16's public
        // decorator still supplies its actual slots, so retain the button using
        // the same default placement as this version's RecipeLayout constructor.
        return layout.map(IRecipeLayoutDrawable::getRecipeTransferButtonArea)
                .orElseGet(() -> new Rect2i(category.getWidth() + 6, category.getHeight() - 13, 13, 13));
    }

    @Override public void renderRecipeButtonTooltips(Screen screen, GuiGraphics graphics, int mouseX, int mouseY) {
        if (screen != frameScreen || !isRecipesGui(screen)) return;
        buttonFrame.end();
        for (Control control : controls) {
            if (contains(control.star(), mouseX, mouseY)) {
                graphics.renderTooltip(Minecraft.getInstance().font,
                        RecipeInteractionService.tooltip(RecipeInteractionService.state(control.recipe())), mouseX, mouseY);
                return;
            }
            if (control.skip() != null && contains(control.skip(), mouseX, mouseY)) {
                graphics.renderTooltip(Minecraft.getInstance().font, Component.translatable("screen.wishlist.skip_tooltip"), mouseX, mouseY);
                return;
            }
        }
    }

    private static boolean contains(Rect2i area, double x, double y) {
        return x >= area.getX() && x < area.getX() + area.getWidth()
                && y >= area.getY() && y < area.getY() + area.getHeight();
    }

    private static boolean contains(int x, int y, double mouseX, double mouseY) {
        return mouseX >= x && mouseX < x + 12 && mouseY >= y && mouseY < y + 12;
    }

    private static Rect2i screenRect(org.joml.Matrix4f transform, int x, int y) {
        var first = new Vector4f(x, y, 0, 1).mul(transform);
        var last = new Vector4f(x + 12, y + 12, 0, 1).mul(transform);
        int left = (int) Math.floor(Math.min(first.x(), last.x()));
        int top = (int) Math.floor(Math.min(first.y(), last.y()));
        return new Rect2i(left, top, (int) Math.ceil(Math.max(first.x(), last.x())) - left,
                (int) Math.ceil(Math.max(first.y(), last.y())) - top);
    }

    @Override public void onRuntimeAvailable(IJeiRuntime value) {
        runtime = value; resolver = new JeiGenericRecipeResolver(value);
        RecipeViewerRouter.registerJeiBridge(this);
    }
    @Override public void onRuntimeUnavailable() {
        RecipeViewerRouter.unregisterJeiBridge(this);
        resolver = null; runtime = null; controls.clear(); frameScreen = null; buttonFrame.clear();
    }
    @Override public boolean isRecipesGuiOpen() { return isRecipesGui(Minecraft.getInstance().screen); }
    @Override public boolean isRecipesGui(Screen screen) { return runtime != null && screen != null && screen == runtime.getRecipesGui(); }
    @Override public RecipeResolver recipeResolver() { return resolver; }
    @Override public void beginRecipeButtonFrame(Screen screen) {
        frameScreen = screen;
        controls.clear();
        buttonFrame.begin(screen);
    }
    @Override public boolean handleRecipeButtonMousePress(Screen screen, double x, double y, int button) {
        if (screen == null || screen != frameScreen || !isRecipesGui(screen)) return false;
        for (Control control : List.copyOf(controls)) {
            if (button == 0 && control.skip() != null && contains(control.skip(), x, y)
                    && RecipeInteractionService.canSkipAutomaticSelection()) return RecipeInteractionService.skipAutomaticSelection();
            if (contains(control.star(), x, y)) {
                var state = RecipeInteractionService.state(control.recipe());
                return state.enabled() && state.recipe().isPresent()
                        && RecipeInteractionService.handleClick(screen, state.recipe().orElseThrow(), button);
            }
        }
        return false;
    }
    @Override public boolean canTransfer(RecipeKey key, AbstractContainerScreen<?> screen) { return resolver != null && resolver.canTransfer(key, screen); }
    @Override public boolean hasIngredients(RecipeKey key, AbstractContainerScreen<?> screen) { return resolver != null && resolver.hasIngredients(key, screen); }
    @Override public boolean transfer(RecipeKey key, AbstractContainerScreen<?> screen) { return resolver != null && resolver.transfer(key, screen); }
    @Override public boolean showRecipes(ItemStack stack) {
        if (runtime == null || stack.isEmpty()) return false;
        runtime.getRecipesGui().show(runtime.getJeiHelpers().getFocusFactory().createFocus(RecipeIngredientRole.OUTPUT, VanillaTypes.ITEM_STACK, stack));
        return true;
    }
    @Override public ItemStack hoveredItem(Screen screen) {
        if (runtime == null) return ItemStack.EMPTY;
        if (isRecipesGui(screen)) {
            Optional<ItemStack> hovered = runtime.getRecipesGui().getIngredientUnderMouse(VanillaTypes.ITEM_STACK);
            if (hovered.isPresent()) return hovered.orElseThrow();
        }
        ItemStack item = runtime.getIngredientListOverlay().getIngredientUnderMouse(VanillaTypes.ITEM_STACK);
        if (item != null && !item.isEmpty()) return item;
        item = runtime.getBookmarkOverlay().getIngredientUnderMouse(VanillaTypes.ITEM_STACK);
        return item == null ? ItemStack.EMPTY : item;
    }
}
