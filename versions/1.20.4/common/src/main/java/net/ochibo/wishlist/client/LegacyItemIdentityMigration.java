package net.ochibo.wishlist.client;

import net.minecraft.nbt.TagParser;
import net.ochibo.wishlist.core.model.*;
import net.ochibo.wishlist.core.tree.RecipeNode;
import net.ochibo.wishlist.core.utils.StackResolver;

/** Converts old item NBT identities without changing recipe selections, quantities or progress. */
public final class LegacyItemIdentityMigration {
    private LegacyItemIdentityMigration() {}

    public static Wishlist migrateStored(Wishlist source, java.nio.file.Path file)
            throws java.io.IOException {
        Wishlist migrated = migrate(source);
        var codec = new net.ochibo.wishlist.core.persistence.WishlistBinaryCodec();
        var original = new java.io.ByteArrayOutputStream();
        var converted = new java.io.ByteArrayOutputStream();
        codec.write(source, original);
        codec.write(migrated, converted);
        if (!java.util.Arrays.equals(original.toByteArray(), converted.toByteArray())) backup(file);
        return migrated;
    }

    public static void backup(java.nio.file.Path file) throws java.io.IOException {
        var backup = file.resolveSibling(file.getFileName() + ".pre-1.20.4.bak");
        if (java.nio.file.Files.exists(backup) && !java.nio.file.Files.isRegularFile(backup))
            throw new java.io.IOException("Migration backup is not a regular file: " + backup);
        if (java.nio.file.Files.isRegularFile(file) && !java.nio.file.Files.exists(backup))
            java.nio.file.Files.copy(file, backup);
    }

    public static String key(String key) {
        if (key == null) return null;
        try {
            var identity = ResourceIdentity.parse(key);
            if (!identity.kind().equals("item")) return key;
            var data = identity.tag() == null ? null : TagParser.parseTag(identity.tag());
            var stack = StackResolver.stack(key);
            // Preserve unavailable mod data and unchanged identities byte for byte.
            if (stack.isEmpty()) return key;
            String converted = StackResolver.id(stack);
            var current = ResourceIdentity.parse(converted);
            if (identity.registryId().equals(current.registryId())
                    && java.util.Objects.equals(data, stack.getTag())) return key;
            return converted;
        } catch (RuntimeException | com.mojang.brigadier.exceptions.CommandSyntaxException invalid) {
            return key;
        }
    }

    /** Completed material rows use a canonical set of identities, not one identity. */
    public static String materialKey(String material) {
        return java.util.Arrays.stream(material.split("\u0000", -1))
                .map(candidate -> key(candidate)).distinct().sorted()
                .collect(java.util.stream.Collectors.joining("\u0000"));
    }

    public static Wishlist migrate(Wishlist source) {
        var entries = source.entries().stream().map(entry -> WishlistEntry.restore(entry.id(),
                key(entry.outputItemId()), entry.requestedCount(), entry.rootRecipe(),
                entry.children().stream().map(node -> node(node)).toList(),
                entry.completed(), entry.craftedCount())).toList();
        return Wishlist.restore(source.id(), source.name(), source.createdAtEpochMillis(),
                source.updatedAtEpochMillis(), entries);
    }

    private static RecipeNode node(RecipeNode source) {
        var ingredient = source.ingredient();
        var result = new RecipeNode(source.id(), new IngredientChoice(key(ingredient.displayKey()),
                ingredient.candidates().stream().map(candidate -> key(candidate)).toList(), ingredient.count()));
        result.restoreState(source.selectedRecipe(), key(source.selectedCandidateItemId()),
                source.expanded(), source.terminalReason(),
                source.children().stream().map(child -> node(child)).toList());
        result.restoreProgress(source.craftedCount());
        return result;
    }
}
