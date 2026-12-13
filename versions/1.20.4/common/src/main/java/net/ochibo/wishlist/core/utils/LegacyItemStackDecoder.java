package net.ochibo.wishlist.core.utils;

import net.minecraft.SharedConstants;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.NbtOps;
import net.minecraft.nbt.TagParser;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.datafix.DataFixers;
import net.minecraft.util.datafix.fixes.References;
import net.minecraft.world.item.ItemStack;
import net.ochibo.wishlist.core.model.ResourceIdentity;

/** Shared official item-stack migration; loader-specific fluid decoding stays separate. */
final class LegacyItemStackDecoder {
    private LegacyItemStackDecoder() {}

    static ItemStack decode(String key) {
        if (key == null || key.isBlank()) return ItemStack.EMPTY;
        var identity = ResourceIdentity.parse(key);
        if (!identity.kind().equals("item")) return ItemStack.EMPTY;
        var id = ResourceLocation.tryParse(identity.registryId());
        if (id == null) return ItemStack.EMPTY;
        // Current plain items need no DFU. Missing IDs may be official renames,
        // including untagged grass -> short_grass, so resolve those after DFU.
        if (identity.tag() == null && BuiltInRegistries.ITEM.containsKey(id))
            return new ItemStack(BuiltInRegistries.ITEM.get(id));
        try {
            var serialized = new CompoundTag();
            serialized.putString("id", identity.registryId());
            serialized.putByte("Count", (byte) 1);
            if (identity.tag() != null) serialized.put("tag", TagParser.parseTag(identity.tag()));
            var converted = DataFixers.getDataFixer().update(References.ITEM_STACK,
                    new com.mojang.serialization.Dynamic<>(NbtOps.INSTANCE, serialized),
                    3465, SharedConstants.getCurrentVersion().getDataVersion().getVersion());
            return ItemStack.of((CompoundTag) converted.getValue());
        } catch (Exception invalid) {
            return ItemStack.EMPTY;
        }
    }
}
