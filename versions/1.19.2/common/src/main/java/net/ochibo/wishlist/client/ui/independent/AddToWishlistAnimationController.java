package net.ochibo.wishlist.client.ui.independent;

import net.ochibo.wishlist.client.ui.LegacyGui;

import com.mojang.math.Vector3f;
import net.minecraft.client.Minecraft;
import net.minecraft.Util;
import com.mojang.blaze3d.vertex.PoseStack;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.world.item.ItemStack;
import net.ochibo.wishlist.client.WishlistContainerButton;
import net.ochibo.wishlist.client.ui.UISounds;
import net.ochibo.wishlist.client.ui.UiText;

import java.util.ArrayList;
import java.util.List;

/** Item icons and elapsed ages for custom drawing after successful additions. */
public final class AddToWishlistAnimationController {
    private static final int MAX_FLIGHTS = 32;
    private static final long MAX_AGE_MS = AddToWishlistMotion.DURATION_MS;

    static final class AnimationStack {
        final ItemStack stack;
        final float[] motion = new float[5];
        long age;

        AnimationStack(ItemStack stack) {
            this.stack = stack;
        }

        void advance(long elapsedMillis) {
            age += Math.min(Math.max(0, elapsedMillis), MAX_AGE_MS - age);
        }

        boolean expired() {
            return age >= MAX_AGE_MS;
        }
    }

    private static final List<AnimationStack> animationStacks = new ArrayList<>();
    private static final AddToWishlistAnimationIUI UI = new AddToWishlistAnimationIUI();
    private static long lastUpdatedAt;

    private AddToWishlistAnimationController() {}

    public static void onItemAdded(String itemId) {
        Minecraft mc = Minecraft.getInstance();
        if (mc == null || mc.player == null || mc.level == null) return;
        var window = mc.getWindow();
        if (window.getScreenWidth() <= 0 || window.getScreenHeight() <= 0) return;
        addStack(UiText.itemStack(itemId));
        UISounds.playPop();
    }

    public static void addStack(ItemStack stack) {
        if (stack == null || stack.isEmpty()) return;
        advanceAnimations(Util.getMillis());
        ItemStack icon = stack.copy();
        icon.setCount(1);
        if (animationStacks.size() >= MAX_FLIGHTS) animationStacks.remove(0);
        animationStacks.add(new AnimationStack(icon));
        IndependentUIManager.getInstance().register(UI);
        UI.show();
    }

    public static void clear() {
        animationStacks.clear();
        lastUpdatedAt = 0;
        UI.hide();
    }

    private static void advanceAnimations(long now) {
        long elapsed = Math.max(0, now - lastUpdatedAt);
        for (AnimationStack stack : animationStacks) stack.advance(elapsed);
        lastUpdatedAt = now;
    }

    public static final class AddToWishlistAnimationIUI extends IndependentUI {
        private AddToWishlistAnimationIUI() {
            hide();
        }

        @Override
        protected void render(PoseStack graphics, Screen currentScreen, int mouseX, int mouseY, float partialTick) {
            advanceAnimations(Util.getMillis());

            animationStacks.removeIf(AnimationStack::expired);

            for (int i = 0; i < animationStacks.size(); i++) {
                final AnimationStack flight = animationStacks.get(i);
                renderStack(graphics, currentScreen, flight, i);
            }

            if (animationStacks.isEmpty()) hide();
        }

        private void renderStack(PoseStack graphics, Screen currentScreen, AnimationStack flight, int index) {
            var position = WishlistContainerButton.getPosition(currentScreen);
            if (position == null) return;

            AddToWishlistMotion.sample(flight.age, flight.motion);
            float[] a = flight.motion;
            float centerX = position.x() + position.width() * 0.5f + a[0];
            float centerY = position.y() + position.height() * 0.5f + a[1];

            graphics.pushPose();
            graphics.translate(centerX, centerY, 200.0f + index * 64);
            graphics.mulPose(Vector3f.ZP.rotationDegrees(a[3]));
            graphics.scale(a[2], a[2], 1.0f);
            LegacyGui.renderItem(graphics, flight.stack, -8, -8);
            graphics.popPose();
        }
    }
}
