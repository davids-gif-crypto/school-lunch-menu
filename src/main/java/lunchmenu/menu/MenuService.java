package lunchmenu.menu;

import java.time.Clock;
import java.time.DayOfWeek;
import java.time.Instant;
import java.time.LocalDate;
import java.time.temporal.TemporalAdjusters;
import java.util.Optional;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.dao.DataAccessException;
import org.springframework.stereotype.Service;

/**
 * Decides which menu to show: a fresh saved copy, a new download, or an older copy in an outage.
 *
 * <p>However many students open the app at lunch, they cause at most one request to the menu
 * source.
 */
@Service
public class MenuService {

    /** Limiting the range stops anyone from making us download thousands of weeks. */
    static final int WEEKS_BACK = 1;
    static final int WEEKS_AHEAD = 4;

    private static final Logger log = LoggerFactory.getLogger(MenuService.class);

    private final MenuSource source;
    private final MenuStore store;
    private final MenuProperties settings;
    private final Clock clock;

    /** After a failure, leave the source alone until this time. */
    private Instant doNotAskBefore = Instant.MIN;

    public MenuService(MenuSource source, MenuStore store, MenuProperties settings, Clock clock) {
        this.source = source;
        this.store = store;
        this.settings = settings;
        this.clock = clock;
    }

    /** Today's date at the school, whatever time zone the server is in. */
    public LocalDate today() {
        return LocalDate.now(clock.withZone(settings.timeZone()));
    }

    public boolean canShowWeekOf(LocalDate date) {
        LocalDate thisSunday = sundayOf(today());
        LocalDate first = thisSunday.minusWeeks(WEEKS_BACK);
        LocalDate last = thisSunday.plusWeeks(WEEKS_AHEAD).plusDays(6);
        return !date.isBefore(first) && !date.isAfter(last);
    }

    /** Gets the week that contains the given day. */
    public MenuResult weekOf(LocalDate date) {
        if (!canShowWeekOf(date)) {
            throw new WeekOutOfRangeException();
        }
        LocalDate sunday = sundayOf(date);
        return store.find(sunday)
                .filter(this::isFresh)
                .map(saved -> result(saved, false))
                .orElseGet(() -> refresh(sunday));
    }

    /**
     * Only one thread can be in here at a time. Others wait, then find the copy the first one saved.
     */
    private synchronized MenuResult refresh(LocalDate sunday) {
        Optional<SavedWeek> saved = store.find(sunday);
        if (saved.filter(this::isFresh).isPresent()) {
            return result(saved.get(), false);
        }
        try {
            SavedWeek downloaded = download(sunday);
            return result(downloaded, false);
        } catch (MenuSourceException e) {
            log.warn("Could not refresh the week of {}: {}", sunday, e.getMessage());
            return saved.map(old -> result(old, true))
                    .orElseThrow(() -> new MenuUnavailableException(e));
        }
    }

    private SavedWeek download(LocalDate sunday) {
        if (clock.instant().isBefore(doNotAskBefore)) {
            throw new MenuSourceException("Waiting before asking again after a recent failure");
        }
        SavedWeek downloaded;
        try {
            downloaded = new SavedWeek(source.fetchWeek(sunday), clock.instant());
        } catch (MenuSourceException e) {
            doNotAskBefore = clock.instant().plus(settings.retryAfterFailure());
            throw e;
        }
        try {
            store.save(downloaded);
        } catch (DataAccessException e) {
            // Students can still see the menu we just downloaded.
            log.error("Could not save the week of {}", sunday, e);
        }
        return downloaded;
    }

    private boolean isFresh(SavedWeek saved) {
        return clock.instant().isBefore(saved.savedAt().plus(settings.refreshAfter()));
    }

    private MenuResult result(SavedWeek saved, boolean outdated) {
        return new MenuResult(saved.week(), today(), saved.savedAt(), outdated);
    }

    private static LocalDate sundayOf(LocalDate date) {
        return date.with(TemporalAdjusters.previousOrSame(DayOfWeek.SUNDAY));
    }
}
