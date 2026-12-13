package net.ochibo.wishlist.api.recipe;

import net.minecraft.nbt.CompoundTag;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.network.chat.Component;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.material.Fluid;
import net.minecraft.world.level.material.Fluids;

/** Fabric-side fluid value used by the recipe expansion API. Amounts use millibuckets. */
public final class FluidStack {
    public static final FluidStack EMPTY = new FluidStack(Fluids.EMPTY, 0);

    private final Fluid fluid;
    private int amount;
    private final net.minecraft.core.component.PatchedDataComponentMap components =
            new net.minecraft.core.component.PatchedDataComponentMap(net.minecraft.core.component.DataComponentMap.EMPTY);

    public FluidStack(Fluid fluid, int amount) {
        this.fluid = fluid;
        this.amount = amount;
    }

    public Fluid getFluid() { return fluid; }
    public int getAmount() { return amount; }
    public void setAmount(int amount) { this.amount = amount; }
    public boolean isEmpty() { return fluid == Fluids.EMPTY || amount <= 0; }
    public net.minecraft.core.component.DataComponentPatch getComponentsPatch() { return components.asPatch(); }
    public void applyComponents(net.minecraft.core.component.DataComponentPatch patch) { components.applyPatch(patch); }

    /** Legacy API data is retained as custom_data, the vanilla component for arbitrary NBT. */
    public boolean hasTag() { return getTag() != null; }
    public CompoundTag getTag() {
        var data = components.get(net.minecraft.core.component.DataComponents.CUSTOM_DATA);
        return data == null ? null : data.copyTag();
    }
    public void setTag(CompoundTag tag) {
        if (tag == null || tag.isEmpty()) components.remove(net.minecraft.core.component.DataComponents.CUSTOM_DATA);
        else components.set(net.minecraft.core.component.DataComponents.CUSTOM_DATA, net.minecraft.world.item.component.CustomData.of(tag));
    }
    public Component getDisplayName() {
        var bucket = fluid.getBucket();
        return bucket == Items.AIR ? Component.literal(BuiltInRegistries.FLUID.getKey(fluid).toString())
                : new ItemStack(bucket).getHoverName();
    }

    public Component getHoverName() {
        return getDisplayName();
    }

    public FluidStack copy() {
        FluidStack copy = new FluidStack(fluid, amount);
        copy.applyComponents(getComponentsPatch());
        return copy;
    }
}
