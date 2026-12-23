package lunchmenu.menu;

import java.time.LocalDate;
import java.util.Optional;

/** Keeps downloaded menus so we can reuse them and survive outages. */
public interface MenuStore {

    Optional<SavedWeek> find(LocalDate sunday);

    /** Saves a week, replacing any older copy of the same week. */
    void save(SavedWeek saved);
}
