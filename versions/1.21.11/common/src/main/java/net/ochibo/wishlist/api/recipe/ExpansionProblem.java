package net.ochibo.wishlist.api.recipe;

import java.util.Objects;
import net.minecraft.resources.Identifier;

/** Stable machine-readable problem code and human-readable diagnostic detail. */
public final class ExpansionProblem {
    private final Identifier code;
    private final String message;

    private ExpansionProblem(Identifier code, String message) {
        this.code = Objects.requireNonNull(code, "code");
        this.message = Objects.requireNonNull(message, "message");
    }
    public static ExpansionProblem of(Identifier code, String message) {
        return new ExpansionProblem(code, message);
    }
    public Identifier code() { return code; }
    public String message() { return message; }
}
