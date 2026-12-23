package lunchmenu.web;

import java.time.Instant;
import java.time.LocalDate;
import java.util.List;
import lunchmenu.menu.Allergen;
import lunchmenu.menu.DayStatus;
import lunchmenu.menu.MenuDay;
import lunchmenu.menu.Station;

/**
 * The JSON sent to the web page for one week.
 *
 * @param demo         true when the menus are made up
 * @param previousWeek the date to ask for next when going back, or null at the limit
 * @param nextWeek     the date to ask for next when going forward, or null at the limit
 * @param outdated     true when this is the last saved menu because the source is down
 * @param allergens    every allergen the filter can offer
 */
public record MenuReply(
        boolean demo,
        LocalDate today,
        LocalDate weekStart,
        LocalDate previousWeek,
        LocalDate nextWeek,
        Instant updatedAt,
        boolean outdated,
        List<Allergen> allergens,
        List<Day> days) {

    public record Day(LocalDate date, DayStatus status, String note, List<Station> stations) {

        static Day from(MenuDay day) {
            return new Day(day.date(), day.status(), day.note(), day.stations());
        }
    }
}
