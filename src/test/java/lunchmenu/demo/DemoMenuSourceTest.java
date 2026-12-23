package lunchmenu.demo;

import static org.assertj.core.api.Assertions.assertThat;

import java.time.Duration;
import java.time.LocalDate;
import java.time.ZoneId;
import java.util.List;
import lunchmenu.TestClock;
import lunchmenu.menu.DayStatus;
import lunchmenu.menu.MenuDay;
import lunchmenu.menu.MenuProperties;
import org.junit.jupiter.api.Test;

class DemoMenuSourceTest {

    private static final LocalDate THIS_SUNDAY = LocalDate.of(2030, 3, 3);

    private final DemoMenuSource demo = new DemoMenuSource(
            new TestClock("2030-03-06T17:00:00Z"),
            new MenuProperties(ZoneId.of("America/New_York"), Duration.ofHours(2), Duration.ofMinutes(5)));

    @Test
    void showsEveryKindOfDay() {
        assertThat(statuses(0)).containsExactly(DayStatus.WEEKEND, DayStatus.MENU, DayStatus.MENU,
                DayStatus.MENU, DayStatus.MENU, DayStatus.MENU, DayStatus.WEEKEND);
        assertThat(statuses(1)).startsWith(DayStatus.WEEKEND, DayStatus.CLOSED, DayStatus.MENU);
        assertThat(statuses(3)).contains(DayStatus.NOT_POSTED).doesNotContain(DayStatus.MENU);
    }

    private List<DayStatus> statuses(int weeksAhead) {
        return demo.fetchWeek(THIS_SUNDAY.plusWeeks(weeksAhead)).days().stream().map(MenuDay::status).toList();
    }
}
