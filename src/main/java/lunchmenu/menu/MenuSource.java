package lunchmenu.menu;

import java.time.LocalDate;

/** Somewhere menus come from: Nutrislice in the real app, made-up menus in demo mode. */
public interface MenuSource {

    /**
     * Gets the week that starts on the given Sunday.
     *
     * @throws MenuSourceException if the source is down or its answer cannot be trusted
     */
    MenuWeek fetchWeek(LocalDate sunday);
}
