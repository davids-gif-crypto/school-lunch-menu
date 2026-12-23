package lunchmenu.menu;

import java.time.DayOfWeek;
import java.time.LocalDate;
import java.util.List;

/**
 * One day of lunch.
 *
 * @param closed true when the source marks the day as a holiday or closure
 * @param note   the source's reason for the closure, often empty
 */
public record MenuDay(LocalDate date, boolean closed, String note, List<Station> stations) {

    /** Real food always wins, so a menu is never hidden behind a "closed" or "weekend" message. */
    public DayStatus status() {
        if (!stations.isEmpty()) {
            return DayStatus.MENU;
        }
        if (closed) {
            return DayStatus.CLOSED;
        }
        DayOfWeek day = date.getDayOfWeek();
        if (day == DayOfWeek.SATURDAY || day == DayOfWeek.SUNDAY) {
            return DayStatus.WEEKEND;
        }
        return DayStatus.NOT_POSTED;
    }
}
