package lunchmenu.menu;

import static org.assertj.core.api.Assertions.assertThat;

import java.time.LocalDate;
import java.util.List;
import org.junit.jupiter.api.Test;

class MenuDayTest {

    private static final LocalDate MONDAY = LocalDate.of(2030, 3, 4);
    private static final LocalDate SATURDAY = LocalDate.of(2030, 3, 9);
    private static final List<Station> SOME_FOOD = List.of(new Station(
            "Sample Grill", List.of(new Food("Rocket Burger", "", null, List.of(), List.of()))));

    @Test
    void picksTheRightMessageForEachKindOfDay() {
        assertThat(new MenuDay(MONDAY, false, "", SOME_FOOD).status()).isEqualTo(DayStatus.MENU);
        assertThat(new MenuDay(MONDAY, true, "", List.of()).status()).isEqualTo(DayStatus.CLOSED);
        assertThat(new MenuDay(MONDAY, false, "", List.of()).status()).isEqualTo(DayStatus.NOT_POSTED);
        assertThat(new MenuDay(SATURDAY, false, "", List.of()).status()).isEqualTo(DayStatus.WEEKEND);
    }

    @Test
    void neverHidesARealMenu() {
        assertThat(new MenuDay(SATURDAY, false, "", SOME_FOOD).status()).isEqualTo(DayStatus.MENU);
        assertThat(new MenuDay(MONDAY, true, "", SOME_FOOD).status()).isEqualTo(DayStatus.MENU);
    }
}
