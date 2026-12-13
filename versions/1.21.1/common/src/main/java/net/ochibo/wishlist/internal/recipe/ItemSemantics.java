package net.ochibo.wishlist.internal.recipe;

import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.Tag;
import net.minecraft.world.item.ItemStack;

import java.util.TreeSet;
import net.minecraft.core.RegistryAccess;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.core.component.DataComponentPatch;
import net.minecraft.core.component.DataComponents;
import net.minecraft.nbt.NbtOps;
import net.minecraft.resources.RegistryOps;

/** Shared material identity for native recipes and recipe viewers.
 * Unknown mod data is retained; only presentation metadata is discarded.
 */
public final class ItemSemantics {
    private static final java.util.Set<String> TOOLTIP_FLAG_COMPONENTS = java.util.Set.of(
            "minecraft:enchantments", "minecraft:stored_enchantments",
            "minecraft:attribute_modifiers", "minecraft:dyed_color", "minecraft:trim",
            "minecraft:unbreakable", "minecraft:can_break", "minecraft:can_place_on");

    private ItemSemantics() {}

    public static CompoundTag recipeTag(ItemStack stack) {
        return recipeTag(stack, registryAccess());
    }

    public static RegistryAccess registryAccess() {
        var client = net.minecraft.client.Minecraft.getInstance();
        return client != null && client.level != null ? client.level.registryAccess()
                : RegistryAccess.fromRegistryOfRegistries(BuiltInRegistries.REGISTRY);
    }

    public static CompoundTag recipeTag(ItemStack stack, RegistryAccess registries) {
        if (stack == null || stack.isEmpty()) return null;
        var patch = stack.getComponentsPatch().forget(type -> type == DataComponents.CUSTOM_NAME
                || type == DataComponents.LORE || type == DataComponents.HIDE_TOOLTIP
                || type == DataComponents.HIDE_ADDITIONAL_TOOLTIP);
        if (patch.isEmpty() && !stack.has(DataComponents.DAMAGE)
                && !stack.has(DataComponents.FIREWORKS) && !stack.has(DataComponents.POT_DECORATIONS)) return null;
        var ops = registries.createSerializationContext(NbtOps.INSTANCE);
        CompoundTag tag = encodePatch(patch, ops);
        if (!tag.isEmpty()) {
            normalizeTooltipFlags(tag, ops);
            discardPrototypeMatches(tag, stack.getPrototype(), ops);
        }
        // These prototype values were concrete NBT conditions in 1.20.1. Dropping
        // them would let damaged tools, other rocket flights or patterned pots match.
        retainSemanticComponent(tag, stack, DataComponents.DAMAGE, ops);
        retainSemanticComponent(tag, stack, DataComponents.FIREWORKS, ops);
        retainSemanticComponent(tag, stack, DataComponents.POT_DECORATIONS, ops);
        var mapProcessing = stack.get(DataComponents.MAP_POST_PROCESSING);
        if (mapProcessing != null) tag.putString("wishlist:map_post_processing", mapProcessing.name());
        return tag.isEmpty() ? null : tag;
    }

    private static CompoundTag encodePatch(DataComponentPatch patch, RegistryOps<Tag> ops) {
        if (patch.isEmpty()) return new CompoundTag();
        var direct = DataComponentPatch.CODEC.encodeStart(ops, patch).result();
        if (direct.isPresent() && direct.get() instanceof CompoundTag compound) return compound;
        CompoundTag fallback = new CompoundTag();
        for (var entry : patch.entrySet()) {
            var type = entry.getKey();
            if (type.isTransient()) continue;
            var id = BuiltInRegistries.DATA_COMPONENT_TYPE.getKey(type);
            if (id == null) continue;
            var value = entry.getValue();
            if (value.isEmpty()) {
                fallback.put("!" + id, new CompoundTag());
            } else {
                Tag encoded = encodeValue(type, value.get(), ops);
                if (encoded != null) fallback.put(id.toString(), encoded);
            }
        }
        return fallback;
    }

    static void discardPrototypeMatches(CompoundTag tag, net.minecraft.core.component.DataComponentMap defaults,
                                        RegistryOps<Tag> ops) {
        // Discard changes that differ from the prototype only in presentation.
        for (String key : java.util.List.copyOf(tag.getAllKeys())) {
            if (key.startsWith("!")) continue;
            Tag defaultTag = encodePrototypeComponent(defaults, key, ops);
            if (defaultTag != null && java.util.Objects.equals(tag.get(key), defaultTag)) tag.remove(key);
        }
    }

    private static Tag encodePrototypeComponent(net.minecraft.core.component.DataComponentMap defaults, String key,
                                                RegistryOps<Tag> ops) {
        var id = net.minecraft.resources.ResourceLocation.tryParse(key);
        if (id == null) return null;
        var type = BuiltInRegistries.DATA_COMPONENT_TYPE.get(id);
        if (type == null) return null;
        Object defaultValue = defaults.get(type);
        if (defaultValue == null) return null;
        Tag encoded = encodeValue(type, defaultValue, ops);
        return encoded == null ? null : normalizeTooltipFlag(key, encoded, ops);
    }

    @SuppressWarnings("unchecked")
    private static <T> Tag encodeValue(net.minecraft.core.component.DataComponentType<T> type, Object value,
                                       RegistryOps<Tag> ops) {
        var codec = type.codec();
        if (codec == null) return null;
        return codec.encodeStart(ops, (T) value).result().orElse(null);
    }

    private static <T> void retainSemanticComponent(CompoundTag tag, ItemStack stack,
            net.minecraft.core.component.DataComponentType<T> type, RegistryOps<Tag> ops) {
        T value = stack.get(type);
        if (value == null) return;
        var id = BuiltInRegistries.DATA_COMPONENT_TYPE.getKey(type);
        if (id == null) return;
        Tag encoded = encodeValue(type, value, ops);
        if (encoded != null) tag.put(id.toString(), encoded);
    }

    private static void normalizeTooltipFlags(CompoundTag tag, net.minecraft.resources.RegistryOps<Tag> ops) {
        for (String key : TOOLTIP_FLAG_COMPONENTS) {
            Tag value = tag.get(key);
            if (value != null) {
                Tag normalized = normalizeTooltipFlag(key, value, ops);
                if (normalized != value) tag.put(key, normalized);
            }
        }
    }

    private static Tag normalizeTooltipFlag(String key, Tag value, net.minecraft.resources.RegistryOps<Tag> ops) {
        if (!TOOLTIP_FLAG_COMPONENTS.contains(key)) return value;
        if (!(value instanceof CompoundTag component) || !component.contains("show_in_tooltip")) return value;
        CompoundTag stripped = component.copy();
        stripped.remove("show_in_tooltip");
        var id = net.minecraft.resources.ResourceLocation.tryParse(key);
        var type = id == null ? null : BuiltInRegistries.DATA_COMPONENT_TYPE.get(id);
        if (type == null) return value;
        return normalizeValue(type, stripped, ops).orElse(value);
    }

    private static <T> java.util.Optional<Tag> normalizeValue(net.minecraft.core.component.DataComponentType<T> type,
                                                              Tag value, net.minecraft.resources.RegistryOps<Tag> ops) {
        var codec = type.codec();
        if (codec == null) return java.util.Optional.empty();
        return codec.parse(ops, value).flatMap(parsed -> codec.encodeStart(ops, parsed)).result();
    }

    public static String tagKey(ItemStack stack) {
        return tagKey(stack, registryAccess());
    }

    public static String tagKey(ItemStack stack, RegistryAccess registries) {
        CompoundTag tag = recipeTag(stack, registries);
        if (tag == null) return null;
        CompoundTag envelope = new CompoundTag();
        if (tag.contains("wishlist:map_post_processing")) {
            envelope.putString("wishlist:map_post_processing", tag.getString("wishlist:map_post_processing"));
            tag.remove("wishlist:map_post_processing");
        }
        envelope.put("wishlist:components", tag);
        return canonical(envelope);
    }

    public static String componentKey(DataComponentPatch patch) {
        return componentKey(patch, registryAccess());
    }

    public static String componentKey(DataComponentPatch patch, RegistryAccess registries) {
        if (patch.isEmpty()) return null;
        CompoundTag encoded = encodePatch(patch, registries.createSerializationContext(NbtOps.INSTANCE));
        if (encoded.isEmpty()) return null;
        CompoundTag envelope = new CompoundTag();
        envelope.put("wishlist:components", encoded);
        return canonical(envelope);
    }

    public static DataComponentPatch readComponents(CompoundTag envelope, RegistryAccess registries) {
        if (!envelope.contains("wishlist:components")) throw new IllegalArgumentException("Missing component envelope");
        return DataComponentPatch.CODEC.parse(registries.createSerializationContext(NbtOps.INSTANCE),
                envelope.getCompound("wishlist:components")).getOrThrow();
    }

    public static void applyIdentity(ItemStack stack, CompoundTag envelope, RegistryAccess registries) {
        stack.applyComponents(readComponents(envelope, registries));
        if (envelope.contains("wishlist:map_post_processing")) stack.set(DataComponents.MAP_POST_PROCESSING,
                net.minecraft.world.item.component.MapPostProcessing.valueOf(envelope.getString("wishlist:map_post_processing")));
    }

    /** Vanilla DFU omits these transient 1.20.1 crafting-result tags. */
    public static void restoreLegacyMapProcessing(ItemStack stack, CompoundTag legacyTag) {
        if (!stack.is(net.minecraft.world.item.Items.FILLED_MAP)) return;
        String converted;
        net.minecraft.world.item.component.MapPostProcessing processing;
        if (legacyTag.getInt("map_scale_direction") == 1) {
            converted = "map_scale_direction";
            processing = net.minecraft.world.item.component.MapPostProcessing.SCALE;
        } else if (!legacyTag.contains("map_scale_direction", Tag.TAG_ANY_NUMERIC)
                && legacyTag.contains("map_to_lock", Tag.TAG_BYTE) && legacyTag.getBoolean("map_to_lock")) {
            converted = "map_to_lock";
            processing = net.minecraft.world.item.component.MapPostProcessing.LOCK;
        } else return;
        stack.set(DataComponents.MAP_POST_PROCESSING, processing);
        var custom = stack.get(DataComponents.CUSTOM_DATA);
        if (custom != null) {
            var remaining = custom.copyTag();
            remaining.remove(converted);
            if (remaining.isEmpty()) stack.remove(DataComponents.CUSTOM_DATA);
            else stack.set(DataComponents.CUSTOM_DATA, net.minecraft.world.item.component.CustomData.of(remaining));
        }
    }

    /** Compound order is irrelevant; list order can carry recipe semantics. */
    private static String canonical(Tag tag) {
        if (tag instanceof CompoundTag compound) {
            var parts = new java.util.ArrayList<String>();
            for (String key : new TreeSet<>(compound.getAllKeys())) {
                String encodedKey = key.matches("[A-Za-z0-9._+-]+") ? key : net.minecraft.nbt.StringTag.quoteAndEscape(key);
                parts.add(encodedKey + ":" + canonical(compound.get(key)));
            }
            return "{" + String.join(",", parts) + "}";
        }
        if (tag instanceof ListTag list) {
            var parts = new java.util.ArrayList<String>();
            for (Tag entry : list) parts.add(canonical(entry));
            return "[" + String.join(",", parts) + "]";
        }
        return tag.toString();
    }

    public static boolean matches(ItemStack requested, ItemStack actual) {
        return matches(requested, actual, registryAccess());
    }

    public static boolean matches(ItemStack requested, ItemStack actual, RegistryAccess registries) {
        if (requested.isEmpty() || actual.isEmpty() || requested.getItem() != actual.getItem()) return false;
        CompoundTag wanted = recipeTag(requested, registries);
        return wanted == null || wanted.equals(recipeTag(actual, registries));
    }
}
