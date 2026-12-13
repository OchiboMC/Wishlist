package net.ochibo.wishlist.core.persistence;

import net.ochibo.wishlist.core.model.Wishlist;
import net.ochibo.wishlist.core.workspace.WishlistWorkspace;

import java.io.IOException;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.Collections;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Set;
import java.util.function.UnaryOperator;

/** One world session. Only conversion of Minecraft identities depends on the game version. */
public final class WorkspaceStorage {
    @FunctionalInterface
    public interface Migration {
        Wishlist convert(Wishlist source, Path file) throws IOException;
    }

    @FunctionalInterface
    public interface Backup {
        void copy(Path file) throws IOException;
    }

    private final WishlistWorkspace workspace;
    private final WorkspaceStateRepository states;
    private final List<WishlistRepository.LoadError> errors;
    private final Set<String> completed;

    private WorkspaceStorage(WishlistWorkspace workspace, WorkspaceStateRepository states,
                             List<WishlistRepository.LoadError> errors, Set<String> completed) {
        this.workspace = workspace;
        this.states = states;
        this.errors = List.copyOf(errors);
        this.completed = Collections.unmodifiableSet(completed);
    }

    public WishlistWorkspace workspace() { return workspace; }
    public List<WishlistRepository.LoadError> errors() { return errors; }
    public Set<String> completed() { return completed; }

    public static WorkspaceStorage load(WishlistRepository lists, String defaultName, Migration migration,
                                        UnaryOperator<String> materialKey, Backup backup) {
        var errors = new ArrayList<WishlistRepository.LoadError>();
        var loaded = new ArrayList<Wishlist>();
        try {
            var batch = lists.loadAllTolerant();
            errors.addAll(batch.errors());
            for (Wishlist list : batch.wishlists()) {
                Path file = lists.pathFor(list.id());
                try {
                    loaded.add(migration.convert(list, file));
                } catch (IOException | IllegalArgumentException error) {
                    errors.add(new WishlistRepository.LoadError(file, error.toString(), list.name()));
                    loaded.add(list);
                }
            }
        } catch (IOException error) {
            errors.add(new WishlistRepository.LoadError(lists.directory(), error.toString()));
        }

        var workspace = new WishlistWorkspace(loaded);
        if (loaded.isEmpty()) {
            Wishlist first = workspace.create(defaultName);
            try {
                lists.save(first);
            } catch (IOException error) {
                errors.add(new WishlistRepository.LoadError(lists.pathFor(first.id()), error.toString(), defaultName));
            }
        }

        Path file = lists.directory().resolveSibling("workspace.wstate");
        var states = new WorkspaceStateRepository(file);
        var completed = new LinkedHashSet<String>();
        try {
            var state = states.load().orElse(null);
            if (state != null) {
                var migrated = state.completedMaterials().stream().map(materialKey).toList();
                if (!migrated.equals(state.completedMaterials())) backup.copy(file);
                if (workspace.find(state.activeId()).isPresent()) workspace.setActive(state.activeId());
                workspace.setCombinedSelection(state.combinedSelection());
                completed.addAll(migrated);
            }
        } catch (IOException | IllegalArgumentException error) {
            errors.add(new WishlistRepository.LoadError(file, error.toString(), "workspace.wstate"));
            // Keep the original byte-for-byte, including newer formats, for this entire session.
            states = null;
        }
        return new WorkspaceStorage(workspace, states, errors, completed);
    }

    public void saveState(Set<String> completedMaterials) throws IOException {
        if (states == null || workspace.active().isEmpty()) return;
        states.save(new WorkspaceState(workspace.active().orElseThrow().id(), workspace.combinedSelection(),
                List.copyOf(completedMaterials)));
    }
}
