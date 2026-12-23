package lunchmenu.menu;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import java.time.Duration;
import java.time.Instant;
import java.time.LocalDate;
import java.time.ZoneId;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.atomic.AtomicInteger;
import lunchmenu.TestClock;
import org.junit.jupiter.api.Test;
import org.springframework.dao.DataAccessResourceFailureException;

class MenuServiceTest {

    private static final LocalDate SUNDAY = LocalDate.of(2030, 3, 3);
    private static final LocalDate WEDNESDAY = LocalDate.of(2030, 3, 6);

    private final TestClock clock = new TestClock("2030-03-06T17:00:00Z");
    private final FakeSource source = new FakeSource();
    private final FakeStore store = new FakeStore();
    private final MenuService service = new MenuService(source, store, new MenuProperties(
            ZoneId.of("America/New_York"), Duration.ofHours(2), Duration.ofMinutes(5)), clock);

    @Test
    void downloadsAndSavesAMenuTheFirstTime() {
        MenuResult result = service.weekOf(WEDNESDAY);

        assertThat(result.week().startsOn()).isEqualTo(SUNDAY);
        assertThat(result.today()).isEqualTo(WEDNESDAY);
        assertThat(result.updatedAt()).isEqualTo(clock.instant());
        assertThat(result.outdated()).isFalse();
        assertThat(store.find(SUNDAY)).isPresent();
    }

    @Test
    void reusesAFreshMenuInsteadOfDownloadingAgain() {
        service.weekOf(WEDNESDAY);
        clock.advance(Duration.ofMinutes(119));
        service.weekOf(WEDNESDAY);

        assertThat(source.requests).hasValue(1);
    }

    @Test
    void downloadsAgainOnceTheMenuIsOld() {
        service.weekOf(WEDNESDAY);
        clock.advance(Duration.ofHours(2));
        MenuResult result = service.weekOf(WEDNESDAY);

        assertThat(source.requests).hasValue(2);
        assertThat(result.updatedAt()).isEqualTo(clock.instant());
    }

    @Test
    void showsTheLastSavedMenuDuringAnOutage() {
        Instant firstDownload = service.weekOf(WEDNESDAY).updatedAt();
        clock.advance(Duration.ofHours(3));
        source.down = true;

        MenuResult result = service.weekOf(WEDNESDAY);

        assertThat(result.outdated()).isTrue();
        assertThat(result.updatedAt()).isEqualTo(firstDownload);
    }

    @Test
    void saysSoWhenThereIsNothingToShow() {
        source.down = true;

        assertThatThrownBy(() -> service.weekOf(WEDNESDAY)).isInstanceOf(MenuUnavailableException.class);
    }

    @Test
    void leavesABrokenSourceAloneThenRecovers() {
        source.down = true;
        for (int i = 0; i < 10; i++) {
            assertThatThrownBy(() -> service.weekOf(WEDNESDAY)).isInstanceOf(MenuUnavailableException.class);
        }
        assertThat(source.requests).hasValue(1);

        source.down = false;
        clock.advance(Duration.ofMinutes(5));
        assertThat(service.weekOf(WEDNESDAY).outdated()).isFalse();
    }

    @Test
    void aLunchRushCausesOneDownload() {
        try (ExecutorService students = Executors.newFixedThreadPool(50)) {
            for (int i = 0; i < 200; i++) {
                students.submit(() -> service.weekOf(WEDNESDAY));
            }
        }
        assertThat(source.requests).hasValue(1);
    }

    @Test
    void stillShowsTheMenuWhenSavingFails() {
        store.broken = true;

        assertThat(service.weekOf(WEDNESDAY).week().startsOn()).isEqualTo(SUNDAY);
    }

    @Test
    void onlyAllowsWeeksCloseToToday() {
        assertThat(service.canShowWeekOf(LocalDate.of(2030, 2, 24))).isTrue();
        assertThat(service.canShowWeekOf(LocalDate.of(2030, 4, 6))).isTrue();

        for (LocalDate date : List.of(LocalDate.of(2030, 2, 23), LocalDate.of(2030, 4, 7),
                LocalDate.MIN, LocalDate.MAX)) {
            assertThatThrownBy(() -> service.weekOf(date)).isInstanceOf(WeekOutOfRangeException.class);
        }
        assertThat(source.requests).hasValue(0);
    }

    @Test
    void usesTheSchoolsDateNotTheServers() {
        TestClock lateEvening = new TestClock("2030-03-07T03:00:00Z"); // 10 PM Wednesday in Norwalk
        MenuService evening = new MenuService(source, store, new MenuProperties(
                ZoneId.of("America/New_York"), Duration.ofHours(2), Duration.ofMinutes(5)), lateEvening);

        assertThat(evening.today()).isEqualTo(WEDNESDAY);
    }

    private static class FakeSource implements MenuSource {
        final AtomicInteger requests = new AtomicInteger();
        volatile boolean down;

        @Override
        public MenuWeek fetchWeek(LocalDate sunday) {
            requests.incrementAndGet();
            if (down) {
                throw new MenuSourceException("pretend outage");
            }
            return new MenuWeek(sunday, List.of());
        }
    }

    private static class FakeStore implements MenuStore {
        private final Map<LocalDate, SavedWeek> weeks = new ConcurrentHashMap<>();
        boolean broken;

        @Override
        public Optional<SavedWeek> find(LocalDate sunday) {
            return Optional.ofNullable(weeks.get(sunday));
        }

        @Override
        public void save(SavedWeek saved) {
            if (broken) {
                throw new DataAccessResourceFailureException("pretend full disk");
            }
            weeks.put(saved.week().startsOn(), saved);
        }
    }
}
