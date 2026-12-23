package lunchmenu.web;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.BDDMockito.given;

import java.time.Instant;
import java.time.LocalDate;
import java.util.List;
import lunchmenu.menu.Allergen;
import lunchmenu.menu.Food;
import lunchmenu.menu.MenuDay;
import lunchmenu.menu.MenuResult;
import lunchmenu.menu.MenuService;
import lunchmenu.menu.MenuUnavailableException;
import lunchmenu.menu.MenuWeek;
import lunchmenu.menu.Station;
import lunchmenu.menu.WeekOutOfRangeException;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.boot.webmvc.test.autoconfigure.WebMvcTest;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.assertj.MockMvcTester;

@WebMvcTest(MenuController.class)
@AutoConfigureMockMvc(addFilters = false) // sign-in has its own tests
class MenuControllerTest {

    private static final LocalDate SUNDAY = LocalDate.of(2030, 3, 3);
    private static final LocalDate MONDAY = LocalDate.of(2030, 3, 4);

    @Autowired
    private MockMvcTester mvc;

    @MockitoBean
    private MenuService menus;

    @BeforeEach
    void pretendTodayIsMonday() {
        given(menus.today()).willReturn(MONDAY);
    }

    @Test
    void sendsThisWeekAsJson() {
        Food burger = new Food("Rocket Burger", "Made up", 410, List.of(Allergen.TREE_NUTS), List.of("New Label"));
        MenuDay monday = new MenuDay(MONDAY, false, "", List.of(new Station("Sample Grill", List.of(burger))));
        given(menus.weekOf(MONDAY)).willReturn(new MenuResult(
                new MenuWeek(SUNDAY, List.of(monday)), MONDAY, Instant.parse("2030-03-04T12:00:00Z"), true));
        given(menus.canShowWeekOf(SUNDAY.minusWeeks(1))).willReturn(true);

        assertThat(mvc.get().uri("/api/menu")).hasStatusOk().bodyJson().isLenientlyEqualTo("""
                {
                  "demo": false,
                  "today": "2030-03-04",
                  "weekStart": "2030-03-03",
                  "previousWeek": "2030-02-24",
                  "nextWeek": null,
                  "updatedAt": "2030-03-04T12:00:00Z",
                  "outdated": true,
                  "allergens": ["Milk", "Egg", "Wheat", "Soy", "Peanuts", "Tree Nuts", "Fish", "Shellfish", "Sesame"],
                  "days": [{
                    "date": "2030-03-04",
                    "status": "MENU",
                    "stations": [{
                      "name": "Sample Grill",
                      "foods": [{
                        "name": "Rocket Burger",
                        "description": "Made up",
                        "calories": 410,
                        "allergens": ["Tree Nuts"],
                        "otherLabels": ["New Label"]
                      }]
                    }]
                  }]
                }
                """);
    }

    @Test
    void explainsAnOutageWithoutTechnicalDetails() {
        given(menus.weekOf(any())).willThrow(new MenuUnavailableException(new RuntimeException("secret detail")));

        assertThat(mvc.get().uri("/api/menu")).hasStatus(503)
                .bodyText().contains("try again in a few minutes").doesNotContain("secret detail");
    }

    @Test
    void refusesDatesOutsideTheRange() {
        given(menus.weekOf(any())).willThrow(new WeekOutOfRangeException());

        assertThat(mvc.get().uri("/api/menu?date=1999-01-01")).hasStatus(400);
    }

    @Test
    void refusesTextThatIsNotADate() {
        assertThat(mvc.get().uri("/api/menu?date=<script>")).hasStatus(400)
                .bodyText().doesNotContain("script");
    }
}
