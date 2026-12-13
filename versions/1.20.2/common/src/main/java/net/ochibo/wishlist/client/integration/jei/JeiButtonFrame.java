package net.ochibo.wishlist.client.integration.jei;

import java.util.LinkedHashSet;
import java.util.List;
import java.util.Set;
import net.minecraft.client.renderer.Rect2i;

/** JEI16 consumes exclusion areas during background drawing, before decorators. */
final class JeiButtonFrame {
    private record Area(int x, int y, int width, int height) {
        Area(Rect2i rect) { this(rect.getX(), rect.getY(), rect.getWidth(), rect.getHeight()); }
        Rect2i rectangle() { return new Rect2i(x, y, width, height); }
    }

    private Object screen;
    private Set<Area> published = Set.of();
    private Set<Area> reserved = Set.of();
    private final Set<Area> next = new LinkedHashSet<>();

    void begin(Object currentScreen) {
        if (screen != currentScreen) clear();
        screen = currentScreen;
        reserved = Set.of();
        next.clear();
    }

    List<Rect2i> reserve() {
        reserved = published;
        return published.stream().map(Area::rectangle).toList();
    }

    /** Publish even a new area that must wait until JEI has reserved it. */
    boolean offer(Rect2i rect) {
        var area = new Area(rect);
        next.add(area);
        return reserved.contains(area);
    }

    void end() { published = Set.copyOf(next); }

    void clear() {
        screen = null;
        published = Set.of();
        reserved = Set.of();
        next.clear();
    }
}
