package net.ochibo.wishlist.client;

import net.minecraft.core.RegistryAccess;
import net.minecraft.core.component.DataComponentPatch;
import net.minecraft.core.component.DataComponents;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.StringTag;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.item.component.CustomData;
import net.ochibo.wishlist.core.model.ResourceIdentity;
import net.ochibo.wishlist.core.utils.StackResolver;

/** Known legacy fluid schema; other mod NBT remains intact as custom data. */
public final class LegacyFluidComponents {
    private LegacyFluidComponents() {}

    public static DataComponentPatch migrate(String fluidId, CompoundTag legacy, RegistryAccess registries) {
        var builder = DataComponentPatch.builder();
        var bottleId = ResourceLocation.parse("create:potion_fluid_bottle_type");
        if (!fluidId.equals("create:potion") || !BuiltInRegistries.DATA_COMPONENT_TYPE.containsKey(bottleId))
            return builder.set(DataComponents.CUSTOM_DATA, CustomData.of(legacy)).build();
        var potionTag = legacy.copy();
        String bottle = potionTag.getString("Bottle"); potionTag.remove("Bottle");
        if (!java.util.Set.of("REGULAR", "SPLASH", "LINGERING").contains(bottle)) bottle = "REGULAR";
        var potion = StackResolver.stack(ResourceIdentity.item("minecraft:potion", potionTag.toString()), registries);
        if (potion.isEmpty()) throw new IllegalArgumentException("Legacy Create potion could not be migrated");
        builder.set(DataComponents.POTION_CONTENTS, potion.getOrDefault(DataComponents.POTION_CONTENTS,
                net.minecraft.world.item.alchemy.PotionContents.EMPTY));
        var unknown = potion.get(DataComponents.CUSTOM_DATA);
        if (unknown != null) builder.set(DataComponents.CUSTOM_DATA, unknown);
        setBottle(builder, BuiltInRegistries.DATA_COMPONENT_TYPE.get(bottleId), bottle, registries);
        return builder.build();
    }

    private static <T> void setBottle(DataComponentPatch.Builder builder, net.minecraft.core.component.DataComponentType<T> type,
                                      String bottle, RegistryAccess registries) {
        builder.set(type, type.codecOrThrow().parse(registries.createSerializationContext(net.minecraft.nbt.NbtOps.INSTANCE),
                StringTag.valueOf(bottle.toLowerCase(java.util.Locale.ROOT))).getOrThrow());
    }
}
