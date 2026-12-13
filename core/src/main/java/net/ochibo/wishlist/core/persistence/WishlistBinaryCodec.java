package net.ochibo.wishlist.core.persistence;

import net.ochibo.wishlist.core.model.IngredientChoice;
import net.ochibo.wishlist.core.model.RecipeKey;
import net.ochibo.wishlist.core.model.ResourceIdentity;
import net.ochibo.wishlist.core.model.Wishlist;
import net.ochibo.wishlist.core.model.WishlistEntry;
import net.ochibo.wishlist.core.tree.RecipeNode;
import net.ochibo.wishlist.core.tree.TerminalReason;

import java.io.BufferedInputStream;
import java.io.BufferedOutputStream;
import java.io.DataInputStream;
import java.io.DataOutputStream;
import java.io.EOFException;
import java.io.IOException;
import java.io.InputStream;
import java.io.OutputStream;
import java.nio.ByteBuffer;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.Set;
import java.util.List;
import java.util.UUID;

public final class WishlistBinaryCodec {
    public static final int VERSION = 6;
    private static final byte[] MAGIC = {'W','L','S','T'};
    private static final int MAX_ENTRIES = 100_000;
    private static final int MAX_CHILDREN = 10_000;
    private static final int MAX_CANDIDATES = 10_000;
    private static final int MAX_STRING_BYTES = 1_048_576;
    private static final int MAX_DEPTH = 256;

    public void write(Wishlist wishlist, OutputStream output) throws IOException {
        DataOutputStream out = new DataOutputStream(new BufferedOutputStream(output));
        out.write(MAGIC);
        out.writeInt(VERSION);
        writeUuid(out, wishlist.id());
        writeString(out, wishlist.name());
        out.writeLong(wishlist.createdAtEpochMillis());
        out.writeLong(wishlist.updatedAtEpochMillis());
        writeBoundedSize(out, wishlist.entries().size(), MAX_ENTRIES, "entries");
        for (WishlistEntry entry : wishlist.entries()) writeEntry(out, entry);
        out.flush();
    }

    public Wishlist read(InputStream input) throws IOException {
        DataInputStream in = new DataInputStream(new BufferedInputStream(input));
        byte[] magic = new byte[4];
        in.readFully(magic);
        for (int i = 0; i < MAGIC.length; i++) if (magic[i] != MAGIC[i]) throw new IOException("Invalid WLST magic");
        int version = in.readInt();
        if (version < 1 || version > VERSION) throw new UnsupportedWishlistVersionException(version);
        UUID id = readUuid(in);
        String name = readString(in);
        long created = in.readLong();
        long updated = in.readLong();
        int count = readBoundedSize(in, MAX_ENTRIES, "entries");
        List<WishlistEntry> entries = new ArrayList<>(count);
        Set<UUID> seen = new HashSet<>();
        for (int i = 0; i < count; i++) entries.add(readEntry(in, version, seen));
        return Wishlist.restore(id, name, created, updated, entries);
    }

    /** Reads the safe header name even when a later entry is damaged. */
    public String readName(InputStream input) throws IOException {
        DataInputStream in = new DataInputStream(new BufferedInputStream(input));
        byte[] magic = new byte[4];
        in.readFully(magic);
        for (int i = 0; i < MAGIC.length; i++) if (magic[i] != MAGIC[i]) throw new IOException("Invalid WLST magic");
        int version = in.readInt();
        if (version < 1 || version > VERSION) throw new UnsupportedWishlistVersionException(version);
        readUuid(in);
        return readString(in);
    }

    private void writeEntry(DataOutputStream out, WishlistEntry entry) throws IOException {
        writeUuid(out, entry.id());
        writeString(out, entry.outputItemId());
        out.writeLong(entry.requestedCount());
        writeString(out, entry.rootRecipe().id());
        out.writeBoolean(entry.completed());
        out.writeLong(entry.craftedCount());
        writeBoundedSize(out, entry.children().size(), MAX_CHILDREN, "entry children");
        for (RecipeNode node : entry.children()) writeNode(out, node, 0);
    }

    private WishlistEntry readEntry(DataInputStream in, int version, Set<UUID> seen) throws IOException {
        UUID id = readUuid(in);
        if (!seen.add(id)) throw new IOException("Duplicate entry ID: " + id);
        String output = readIdentity(in);
        long requested = in.readLong();
        if (requested < 0) throw new IOException("Invalid requested count: " + requested);
        RecipeKey root = new RecipeKey(readString(in));
        boolean completed = version >= 4 && in.readBoolean();
        long crafted = version >= 5 ? in.readLong() : 0;
        if (crafted < 0 || crafted > requested) throw new IOException("Invalid crafted count: " + crafted);
        int childCount = readBoundedSize(in, MAX_CHILDREN, "entry children");
        List<RecipeNode> children = new ArrayList<>(childCount);
        for (int i = 0; i < childCount; i++) children.add(readNode(in, 0, version, seen));
        return WishlistEntry.restore(id, output, requested, root, children, completed, crafted);
    }

    private void writeNode(DataOutputStream out, RecipeNode node, int depth) throws IOException {
        if (depth > MAX_DEPTH) throw new IOException("Tree depth exceeds " + MAX_DEPTH);
        writeUuid(out, node.id());
        writeIngredient(out, node.ingredient());
        out.writeBoolean(node.selectedRecipe() != null);
        if (node.selectedRecipe() != null) writeString(out, node.selectedRecipe().id());
        out.writeBoolean(node.selectedCandidateItemId() != null);
        if (node.selectedCandidateItemId() != null) writeString(out, node.selectedCandidateItemId());
        out.writeBoolean(node.expanded());
        out.writeByte(node.terminalReason().ordinal());
        out.writeLong(node.craftedCount());
        writeBoundedSize(out, node.children().size(), MAX_CHILDREN, "node children");
        for (RecipeNode child : node.children()) writeNode(out, child, depth + 1);
    }

    private RecipeNode readNode(DataInputStream in, int depth, int version, Set<UUID> seen) throws IOException {
        if (depth > MAX_DEPTH) throw new IOException("Tree depth exceeds " + MAX_DEPTH);
        UUID id = readUuid(in);
        if (!seen.add(id)) throw new IOException("Duplicate node ID: " + id);
        IngredientChoice ingredient = readIngredient(in);
        RecipeKey selected = in.readBoolean() ? new RecipeKey(readString(in)) : null;
        String selectedCandidate = version >= 2 && in.readBoolean() ? readIdentity(in) : null;
        if (selectedCandidate != null && ingredient.candidates().stream()
                .noneMatch(candidate -> ResourceIdentity.matches(candidate, selectedCandidate))) {
            throw new IOException("Selected candidate does not belong to node " + id);
        }
        boolean expanded = in.readBoolean();
        if (expanded && selected == null) throw new IOException("Expanded node without recipe: " + id);
        int reasonOrdinal = in.readUnsignedByte();
        TerminalReason[] reasons = TerminalReason.values();
        if (reasonOrdinal >= reasons.length) throw new IOException("Invalid terminal reason: " + reasonOrdinal);
        long legacyOverride = version == 5 ? in.readLong() : -1;
        long crafted = version >= 5 ? in.readLong() : 0;
        if (legacyOverride < -1 || crafted < 0 || (version == 5 && legacyOverride >= 0 && crafted > legacyOverride))
            throw new IOException("Invalid node progress");
        int count = readBoundedSize(in, MAX_CHILDREN, "node children");
        List<RecipeNode> children = new ArrayList<>(count);
        for (int i = 0; i < count; i++) children.add(readNode(in, depth + 1, version, seen));
        RecipeNode node = new RecipeNode(id, ingredient);
        node.restoreState(selected, selectedCandidate, expanded, reasons[reasonOrdinal], children);
        node.restoreProgress(crafted);
        return node;
    }

    private void writeIngredient(DataOutputStream out, IngredientChoice ingredient) throws IOException {
        writeString(out, ingredient.displayKey());
        out.writeLong(ingredient.count());
        writeBoundedSize(out, ingredient.candidates().size(), MAX_CANDIDATES, "ingredient candidates");
        for (String candidate : ingredient.candidates()) writeString(out, candidate);
    }

    private IngredientChoice readIngredient(DataInputStream in) throws IOException {
        String key = readString(in);
        long count = in.readLong();
        if (count <= 0) throw new IOException("Invalid ingredient count: " + count);
        int candidateCount = readBoundedSize(in, MAX_CANDIDATES, "ingredient candidates");
        List<String> candidates = new ArrayList<>(candidateCount);
        for (int i = 0; i < candidateCount; i++) candidates.add(readIdentity(in));
        return new IngredientChoice(key, candidates, count);
    }

    private static String readIdentity(DataInputStream in) throws IOException {
        String key = readString(in);
        try {
            ResourceIdentity.parse(key);
        } catch (IllegalArgumentException invalid) {
            throw new IOException("Malformed resource identity", invalid);
        }
        return key;
    }

    private static void writeUuid(DataOutputStream out, UUID id) throws IOException {
        out.writeLong(id.getMostSignificantBits());
        out.writeLong(id.getLeastSignificantBits());
    }

    private static UUID readUuid(DataInputStream in) throws IOException {
        return new UUID(in.readLong(), in.readLong());
    }

    private static void writeString(DataOutputStream out, String value) throws IOException {
        byte[] bytes = value.getBytes(StandardCharsets.UTF_8);
        if (bytes.length > MAX_STRING_BYTES) throw new IOException("String too long");
        out.writeInt(bytes.length);
        out.write(bytes);
    }

    private static String readString(DataInputStream in) throws IOException {
        int length = in.readInt();
        if (length < 0 || length > MAX_STRING_BYTES) throw new IOException("Invalid string length: " + length);
        byte[] bytes = new byte[length];
        in.readFully(bytes);
        return StandardCharsets.UTF_8.newDecoder().decode(ByteBuffer.wrap(bytes)).toString();
    }

    private static void writeBoundedSize(DataOutputStream out, int size, int max, String label) throws IOException {
        if (size < 0 || size > max) throw new IOException(label + " exceeds limit: " + size);
        out.writeInt(size);
    }

    private static int readBoundedSize(DataInputStream in, int max, String label) throws IOException {
        int size;
        try { size = in.readInt(); }
        catch (EOFException e) { throw new IOException("Truncated " + label, e); }
        if (size < 0 || size > max) throw new IOException("Invalid " + label + " count: " + size);
        return size;
    }
}
