package net.ochibo.wishlist.core.model;

import java.util.List;
import java.util.Objects;

public final class ResolvedRecipe {
    private final RecipeKey key;
    private final String outputItemId;
    private final long outputCount;
    private final List<IngredientChoice> ingredients;
    private final boolean supported;
    private final String unsupportedReason;
    private final boolean fallbackAllowed;

    private ResolvedRecipe(RecipeKey key, String outputItemId, long outputCount,
                           List<IngredientChoice> ingredients, boolean supported, String unsupportedReason, boolean fallbackAllowed) {
        this.key = Objects.requireNonNull(key, "key");
        this.outputItemId = Objects.requireNonNull(outputItemId, "outputItemId");
        if (outputItemId.isBlank()) throw new IllegalArgumentException("outputItemId must not be blank");
        if (outputCount <= 0) throw new IllegalArgumentException("outputCount must be positive");
        this.outputCount = outputCount;
        this.ingredients = List.copyOf(Objects.requireNonNull(ingredients, "ingredients"));
        this.supported = supported;
        this.unsupportedReason = unsupportedReason == null ? "" : unsupportedReason;
        this.fallbackAllowed = fallbackAllowed;
    }

    public static ResolvedRecipe supported(RecipeKey key, String outputItemId, long outputCount, List<IngredientChoice> ingredients) {
        return new ResolvedRecipe(key, outputItemId, outputCount, ingredients, true, "", false);
    }

    // Client recipe-book display indices are session-local. Persist the yield and a
    // content identity alongside the ingredient snapshot already stored in WLST.
    static final String DISPLAY_PREFIX = "wishlist:display/";
    public static ResolvedRecipe display(String output, long count, List<IngredientChoice> ingredients) {
        try {
            var digest = java.security.MessageDigest.getInstance("SHA-256");
            for (IngredientChoice ingredient : ingredients) {
                digest.update((ingredient.count() + ":" + ingredient.signature() + "\n")
                        .getBytes(java.nio.charset.StandardCharsets.UTF_8));
            }
            String hash = java.util.HexFormat.of().formatHex(digest.digest());
            return supported(new RecipeKey(DISPLAY_PREFIX + count + "/" + hash), output, count, ingredients);
        } catch (java.security.NoSuchAlgorithmException impossible) {
            throw new IllegalStateException(impossible);
        }
    }

    public static ResolvedRecipe unsupported(RecipeKey key, String outputItemId, long outputCount, String reason) {
        return new ResolvedRecipe(key, outputItemId, outputCount, List.of(), false, reason, true);
    }

    /** A semantic rejection; a viewer must not replace this result with an inferred recipe. */
    public static ResolvedRecipe blocked(RecipeKey key, String outputItemId, long outputCount, String reason) {
        return new ResolvedRecipe(key, outputItemId, outputCount, List.of(), false, reason, false);
    }

    public RecipeKey key() { return key; }
    public String outputItemId() { return outputItemId; }
    public long outputCount() { return outputCount; }
    public List<IngredientChoice> ingredients() { return ingredients; }
    public boolean supported() { return supported; }
    public String unsupportedReason() { return unsupportedReason; }
    public boolean fallbackAllowed() { return fallbackAllowed; }
}
