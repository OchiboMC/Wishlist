package net.ochibo.wishlist.client.integration.jei;

import net.minecraftforge.fluids.FluidStack;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.nbt.CompoundTag;
import net.ochibo.wishlist.core.model.ResourceIdentity;

/** Preserves Forge fluid identity and its native NBT representation. */
final class JeiFluidIdentity {
    private JeiFluidIdentity() {}

    static String id(FluidStack fluid) {
        return net.ochibo.wishlist.core.utils.StackResolver.fluidId(fluid);
    }

    static String id(net.minecraft.world.level.material.Fluid fluid, net.minecraft.core.component.DataComponentPatch tag) {
        if (tag != null && !tag.isEmpty()) throw new IllegalArgumentException("Forge fluid component predicates are unsupported");
        return ResourceIdentity.fluid(BuiltInRegistries.FLUID.getKey(fluid).toString(), null);
    }
}
