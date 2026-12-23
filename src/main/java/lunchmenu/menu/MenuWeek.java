package lunchmenu.menu;

import java.time.LocalDate;
import java.util.List;

/** Seven days of lunch, Sunday to Saturday. */
public record MenuWeek(LocalDate startsOn, List<MenuDay> days) {
}
