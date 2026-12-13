package net.ochibo.wishlist.core.utils;

import net.minecraft.resources.Identifier;
import net.minecraft.nbt.NbtOps;
import net.minecraft.nbt.TagParser;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.core.registries.BuiltInRegistries;
import net.neoforged.neoforge.fluids.FluidStack;
import net.ochibo.wishlist.core.model.ResourceIdentity;

public final class StackResolver {

    private StackResolver() {}

    public static ItemStack stack(String itemId) {
        return stack(itemId, net.ochibo.wishlist.internal.recipe.ItemSemantics.registryAccess());
    }

    public static ItemStack stack(String itemId, net.minecraft.core.RegistryAccess registries) {
        if (itemId == null || itemId.isBlank()) return ItemStack.EMPTY;
        ResourceIdentity identity = ResourceIdentity.parse(itemId);
        if (!identity.kind().equals("item")) return ItemStack.EMPTY;
        Identifier id = Identifier.tryParse(identity.registryId());
        if (id == null || !BuiltInRegistries.ITEM.containsKey(id)) return ItemStack.EMPTY;
        Item item = BuiltInRegistries.ITEM.getValue(id);
        if (item == null) return ItemStack.EMPTY;
        ItemStack stack = new ItemStack(item);
        if (identity.tag() != null) {
            try {
                var data = TagParser.parseCompoundFully(identity.tag());
                if (data.contains("wishlist:components")) {
                    net.ochibo.wishlist.internal.recipe.ItemSemantics.applyIdentity(stack, data, registries);
                } else {
                    var legacy = new net.minecraft.nbt.CompoundTag();
                    legacy.putString("id", identity.registryId()); legacy.putByte("Count", (byte)1);
                    legacy.put("tag", data);
                    var updated = net.minecraft.util.datafix.DataFixers.getDataFixer().update(
                        net.minecraft.util.datafix.fixes.References.ITEM_STACK,
                        new com.mojang.serialization.Dynamic<>(NbtOps.INSTANCE, legacy),
                        3465, net.minecraft.SharedConstants.getCurrentVersion().dataVersion().version());
                    var converted = ItemStack.CODEC.parse(registries.createSerializationContext(NbtOps.INSTANCE),
                            updated.getValue()).result().orElse(ItemStack.EMPTY);
                    net.ochibo.wishlist.internal.recipe.ItemSemantics.restoreLegacyMapProcessing(converted, data);
                    return converted;
                }
            }
            catch (Exception ignored) { return ItemStack.EMPTY; }
        }
        return stack;
    }

    public static String targetOrAir(String itemId) {
        return itemId == null || itemId.isBlank() ? "minecraft:air" : itemId;
    }

    public static String id(ItemStack stack) {
        return id(stack, net.ochibo.wishlist.internal.recipe.ItemSemantics.registryAccess());
    }

    public static String id(ItemStack stack, net.minecraft.core.RegistryAccess registries) {
        return ResourceIdentity.item(idOf(BuiltInRegistries.ITEM.getKey(stack.getItem())),
                net.ochibo.wishlist.internal.recipe.ItemSemantics.tagKey(stack, registries));
    }

    public static String fluidId(FluidStack stack) {
        return fluidId(stack, net.ochibo.wishlist.internal.recipe.ItemSemantics.registryAccess());
    }

    public static String fluidId(FluidStack stack, net.minecraft.core.RegistryAccess registries) {
        return ResourceIdentity.fluid(idOf(BuiltInRegistries.FLUID.getKey(stack.getFluid())),
                net.ochibo.wishlist.internal.recipe.ItemSemantics.componentKey(stack.getComponentsPatch(), registries));
    }

    public static FluidStack fluidStack(String key) {
        return fluidStack(key, net.ochibo.wishlist.internal.recipe.ItemSemantics.registryAccess());
    }

    public static FluidStack fluidStack(String key, net.minecraft.core.RegistryAccess registries) {
        if (key == null || key.isBlank()) return FluidStack.EMPTY;
        ResourceIdentity identity = ResourceIdentity.parse(key);
        if (!identity.kind().equals("fluid")) return FluidStack.EMPTY;
        Identifier id = Identifier.tryParse(identity.registryId());
        if (id == null || !BuiltInRegistries.FLUID.containsKey(id)) return FluidStack.EMPTY;
        var fluid = BuiltInRegistries.FLUID.getValue(id);
        if (fluid == null) return FluidStack.EMPTY;
        FluidStack stack = new FluidStack(fluid, 1000);
        if (identity.tag() != null) {
            try {
                var data = TagParser.parseCompoundFully(identity.tag());
                if (data.contains("wishlist:components")) stack.applyComponents(
                        net.ochibo.wishlist.internal.recipe.ItemSemantics.readComponents(data,
                                registries));
                else stack.applyComponents(net.ochibo.wishlist.client.LegacyFluidComponents.migrate(identity.registryId(), data, registries));
            }
            catch (Exception ignored) { return FluidStack.EMPTY; }
        }
        return stack;
    }

    public static String idOf(Identifier location){
        if (location == null)return "minecraft:air";
        return targetOrAir(location.toString());
    }
}
