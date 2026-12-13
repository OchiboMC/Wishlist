package net.ochibo.wishlist.core.recipe;

import java.util.*;
import java.util.function.Function;

/** Per recipe-manager generation. A null output denotes a dynamic or provider-defined recipe. */
public final class RecipeOutputIndex<R, K> {
    private final Map<K, List<R>> fixed = new HashMap<>();
    private final List<R> dynamic = new ArrayList<>();
    private final Comparator<R> order;

    public RecipeOutputIndex(Collection<? extends R> recipes, Function<R, String> id, Function<R, K> output) {
        order = Comparator.comparing(id);
        for (R recipe : recipes) {
            K key = output.apply(recipe);
            if (key == null) dynamic.add(recipe);
            else fixed.computeIfAbsent(key, ignored -> new ArrayList<>()).add(recipe);
        }
        dynamic.sort(order);
        fixed.values().forEach(list -> list.sort(order));
    }

    public List<R> candidates(K output) {
        List<R> matches = fixed.get(output);
        if (matches == null) return Collections.unmodifiableList(dynamic);
        if (dynamic.isEmpty()) return Collections.unmodifiableList(matches);
        List<R> result = new ArrayList<>(matches.size() + dynamic.size());
        int i = 0;
        for (R recipe : matches) {
            while (i < dynamic.size() && order.compare(dynamic.get(i), recipe) < 0) result.add(dynamic.get(i++));
            result.add(recipe);
        }
        result.addAll(dynamic.subList(i, dynamic.size()));
        return result;
    }
}
