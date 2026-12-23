package lunchmenu.menu;

import java.time.Instant;
import java.time.LocalDate;

/**
 * A week of menus, ready to show.
 *
 * @param today     today's date at the school
 * @param updatedAt when we downloaded this menu
 * @param outdated  true when we could not get a newer copy and are showing the last saved one
 */
public record MenuResult(MenuWeek week, LocalDate today, Instant updatedAt, boolean outdated) {
}
