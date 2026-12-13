package net.ochibo.wishlist.client;

import net.minecraft.core.RegistryAccess;
import net.minecraft.core.component.DataComponents;
import net.minecraft.nbt.Tag;
import net.minecraft.nbt.TagParser;
import net.ochibo.wishlist.core.model.*;
import net.ochibo.wishlist.core.tree.RecipeNode;
import net.ochibo.wishlist.core.utils.StackResolver;

/** Converts old item NBT identities without changing recipe selections, quantities or progress. */
public final class LegacyItemIdentityMigration {
    private LegacyItemIdentityMigration() {}

    public static Wishlist migrateStored(Wishlist source, RegistryAccess registries, java.nio.file.Path file)
            throws java.io.IOException {
        Wishlist migrated = migrate(source, registries);
        var codec = new net.ochibo.wishlist.core.persistence.WishlistBinaryCodec();
        var original = new java.io.ByteArrayOutputStream();
        var converted = new java.io.ByteArrayOutputStream();
        codec.write(source, original);
        codec.write(migrated, converted);
        if (!java.util.Arrays.equals(original.toByteArray(), converted.toByteArray())) backup(file);
        return migrated;
    }

    public static void backup(java.nio.file.Path file) throws java.io.IOException {
        var backup = file.resolveSibling(file.getFileName() + ".pre-1.20.6.bak");
        if (java.nio.file.Files.exists(backup) && !java.nio.file.Files.isRegularFile(backup))
            throw new java.io.IOException("Migration backup is not a regular file: " + backup);
        if (java.nio.file.Files.isRegularFile(file) && !java.nio.file.Files.exists(backup))
            java.nio.file.Files.copy(file, backup);
    }

    public static String key(String key, RegistryAccess registries) {
        if (key == null) return null;
        try {
            var identity = ResourceIdentity.parse(key);
            if (identity.tag() == null) {
                if (!identity.kind().equals("item")) return key;
                var renamed = StackResolver.stack(key, registries);
                return renamed.isEmpty() || identity.registryId().equals(
                        ResourceIdentity.parse(StackResolver.id(renamed, registries)).registryId())
                        ? key : StackResolver.id(renamed, registries);
            }
            var data = TagParser.parseTag(identity.tag());
            boolean components = data.contains("wishlist:components");
            if (identity.kind().equals("fluid")) {
                if (components) return key;
                var fluid = StackResolver.fluidStack(key, registries);
                return fluid.isEmpty() ? key : StackResolver.fluidId(fluid, registries);
            }
            if (!identity.kind().equals("item")) return key;
            if (components && (!data.contains("wishlist:components", Tag.TAG_COMPOUND)
                    || data.getAllKeys().stream().anyMatch(name -> !name.equals("wishlist:components")
                            && !name.equals("wishlist:map_post_processing")))) return key;
            var stack = StackResolver.stack(key, registries);
            // Missing mod items or undecodable data must remain recoverable.
            if (stack.isEmpty()) return key;
            if (components) {
                var recorded = data.getCompound("wishlist:components");
                boolean implicitDefaults = stack.has(DataComponents.DAMAGE) && !recorded.contains("minecraft:damage")
                        || stack.has(DataComponents.FIREWORKS) && !recorded.contains("minecraft:fireworks")
                        || stack.has(DataComponents.POT_DECORATIONS) && !recorded.contains("minecraft:pot_decorations");
                if (!implicitDefaults && identity.registryId().equals(
                        ResourceIdentity.parse(StackResolver.id(stack, registries)).registryId())) return key;
            }
            return StackResolver.id(stack, registries);
        } catch (RuntimeException | com.mojang.brigadier.exceptions.CommandSyntaxException invalid) {
            return key;
        }
    }

    /** Completed material rows use a canonical set of identities, not one identity. */
    public static String materialKey(String material, RegistryAccess registries) {
        return java.util.Arrays.stream(material.split("\u0000", -1))
                .map(candidate -> key(candidate, registries)).distinct().sorted()
                .collect(java.util.stream.Collectors.joining("\u0000"));
    }

    public static Wishlist migrate(Wishlist source, RegistryAccess registries) {
        var entries = source.entries().stream().map(entry -> WishlistEntry.restore(entry.id(),
                key(entry.outputItemId(), registries), entry.requestedCount(), entry.rootRecipe(),
                entry.children().stream().map(node -> node(node, registries)).toList(),
                entry.completed(), entry.craftedCount())).toList();
        return Wishlist.restore(source.id(), source.name(), source.createdAtEpochMillis(),
                source.updatedAtEpochMillis(), entries);
    }

    private static RecipeNode node(RecipeNode source, RegistryAccess registries) {
        var ingredient = source.ingredient();
        var result = new RecipeNode(source.id(), new IngredientChoice(key(ingredient.displayKey(), registries),
                ingredient.candidates().stream().map(candidate -> key(candidate, registries)).toList(), ingredient.count()));
        result.restoreState(source.selectedRecipe(), key(source.selectedCandidateItemId(), registries),
                source.expanded(), source.terminalReason(),
                source.children().stream().map(child -> node(child, registries)).toList());
        result.restoreProgress(source.craftedCount());
        return result;
    }
}
