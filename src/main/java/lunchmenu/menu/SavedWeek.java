package lunchmenu.menu;

import java.time.Instant;

/** A week of menus and the moment we downloaded it. */
public record SavedWeek(MenuWeek week, Instant savedAt) {
}
