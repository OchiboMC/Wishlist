package net.ochibo.wishlist.core.utils;

import net.minecraft.SharedConstants;
import net.minecraft.core.RegistryAccess;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.NbtOps;
import net.minecraft.nbt.TagParser;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.datafix.DataFixers;
import net.minecraft.util.datafix.fixes.References;
import net.minecraft.world.item.ItemStack;
import net.ochibo.wishlist.core.model.ResourceIdentity;
import net.ochibo.wishlist.internal.recipe.ItemSemantics;

/** Official legacy NBT/ID migration shared by all three component-aware adapters. */
final class LegacyItemStackDecoder {
    private LegacyItemStackDecoder() {}

    static ItemStack decode(String key, RegistryAccess registries) {
        if (key == null || key.isBlank()) return ItemStack.EMPTY;
        var identity = ResourceIdentity.parse(key);
        if (!identity.kind().equals("item")) return ItemStack.EMPTY;
        var id = ResourceLocation.tryParse(identity.registryId());
        if (id == null) return ItemStack.EMPTY;
        boolean current = BuiltInRegistries.ITEM.containsKey(id);
        if (identity.tag() == null && current) return new ItemStack(BuiltInRegistries.ITEM.get(id));
        try {
            var data = identity.tag() == null ? null : TagParser.parseTag(identity.tag());
            if (data != null && data.contains("wishlist:components")) {
                var stack = current ? new ItemStack(BuiltInRegistries.ITEM.get(id))
                        : legacy(identity.registryId(), null, registries);
                if (!stack.isEmpty()) ItemSemantics.applyIdentity(stack, data, registries);
                return stack;
            }
            var converted = legacy(identity.registryId(), data, registries);
            if (data != null && !converted.isEmpty()) {
                ItemSemantics.restoreLegacyMapProcessing(converted, data);
                restoreUnknownFireworkData(converted, data);
            }
            return converted;
        } catch (Exception invalid) {
            return ItemStack.EMPTY;
        }
    }

    // Vanilla's componentization fix consumes the entire legacy explosion list.
    // Preserve only unrecognized fields, in their original positions, in custom_data.
    private static void restoreUnknownFireworkData(ItemStack stack, CompoundTag legacy) {
        if (stack.is(net.minecraft.world.item.Items.FIREWORK_STAR)) {
            var explosion = legacy.getCompound("Explosion");
            var unknown = unknownExplosionData(explosion);
            if (!unknown.isEmpty()) {
                var custom = stack.getOrDefault(net.minecraft.core.component.DataComponents.CUSTOM_DATA,
                        net.minecraft.world.item.component.CustomData.EMPTY).copyTag();
                var retained = custom.getCompound("Explosion").copy().merge(unknown);
                custom.put("Explosion", retained);
                stack.set(net.minecraft.core.component.DataComponents.CUSTOM_DATA,
                        net.minecraft.world.item.component.CustomData.of(custom));
            }
            return;
        }
        if (!stack.is(net.minecraft.world.item.Items.FIREWORK_ROCKET)) return;
        var original = legacy.getCompound("Fireworks");
        var preserved = new CompoundTag();
        var flight = original.get("Flight");
        if (flight != null && (!(flight instanceof net.minecraft.nbt.NumericTag number)
                || number.getAsDouble() != number.getAsByte())) preserved.put("Flight", flight.copy());
        var raw = original.get("Explosions");
        if (raw instanceof net.minecraft.nbt.ListTag explosions
                && (explosions.isEmpty() || explosions.getElementType() == net.minecraft.nbt.Tag.TAG_COMPOUND)) {
            var entries = new net.minecraft.nbt.ListTag();
            boolean unknown = false;
            for (int i = 0; i < explosions.size(); i++) {
                var entry = unknownExplosionData(explosions.getCompound(i));
                unknown |= !entry.isEmpty();
                entries.add(entry);
            }
            if (unknown) preserved.put("Explosions", entries);
        } else if (raw != null) {
            // A malformed/vendor list is still recoverable saved data, not an empty list.
            preserved.put("Explosions", raw.copy());
        }
        if (preserved.isEmpty()) return;
        var custom = stack.getOrDefault(net.minecraft.core.component.DataComponents.CUSTOM_DATA,
                net.minecraft.world.item.component.CustomData.EMPTY).copyTag();
        var fireworks = custom.getCompound("Fireworks").copy().merge(preserved);
        custom.put("Fireworks", fireworks);
        stack.set(net.minecraft.core.component.DataComponents.CUSTOM_DATA,
                net.minecraft.world.item.component.CustomData.of(custom));
    }

    private static CompoundTag unknownExplosionData(CompoundTag explosion) {
        var entry = explosion.copy();
        var type = entry.get("Type");
        if (type instanceof net.minecraft.nbt.NumericTag number
                && number.getAsDouble() == number.getAsInt() && number.getAsInt() >= 0 && number.getAsInt() <= 4)
            entry.remove("Type");
        for (String colors : java.util.List.of("Colors", "FadeColors"))
            if (entry.contains(colors, net.minecraft.nbt.Tag.TAG_INT_ARRAY)) entry.remove(colors);
        for (String flag : java.util.List.of("Trail", "Flicker"))
            if (entry.contains(flag, net.minecraft.nbt.Tag.TAG_BYTE)
                    && (entry.getByte(flag) == 0 || entry.getByte(flag) == 1)) entry.remove(flag);
        return entry;
    }

    private static void normalizeLegacyEffectList(CompoundTag tag, String list, String amplifier, String hidden) {
        for (var value : tag.getList(list, net.minecraft.nbt.Tag.TAG_COMPOUND))
            normalizeLegacyEffect((CompoundTag) value, amplifier, hidden);
    }

    private static void normalizeLegacyEffect(CompoundTag effect, String amplifier, String hidden) {
        if (effect.contains(amplifier, net.minecraft.nbt.Tag.TAG_ANY_NUMERIC))
            effect.putByte(amplifier, (byte) Math.max(0, effect.getByte(amplifier)));
        if (effect.contains(hidden, net.minecraft.nbt.Tag.TAG_COMPOUND))
            normalizeLegacyEffect(effect.getCompound(hidden), amplifier, hidden);
    }

    private static ItemStack legacy(String id, CompoundTag tag, RegistryAccess registries) {
        var serialized = new CompoundTag();
        serialized.putString("id", id);
        serialized.putByte("Count", (byte) 1);
        if (tag != null) {
            var copied = tag.copy();
            // Before components, MobEffectInstance read a signed getByte and clamped
            // negatives to zero. The new unsigned-byte codec must not reinterpret
            // old values as levels 128..255. Current component identities bypass this.
            if (java.util.Set.of("minecraft:potion", "minecraft:splash_potion",
                    "minecraft:lingering_potion", "minecraft:tipped_arrow").contains(id)) {
                normalizeLegacyEffectList(copied, "CustomPotionEffects", "Amplifier", "HiddenEffect");
                normalizeLegacyEffectList(copied, "custom_potion_effects", "amplifier", "hidden_effect");
            }
            serialized.put("tag", copied);
        }
        var updated = DataFixers.getDataFixer().update(References.ITEM_STACK,
                new com.mojang.serialization.Dynamic<>(NbtOps.INSTANCE, serialized), 3465,
                SharedConstants.getCurrentVersion().getDataVersion().getVersion());
        return ItemStack.parse(registries, updated.getValue()).orElse(ItemStack.EMPTY);
    }
}
