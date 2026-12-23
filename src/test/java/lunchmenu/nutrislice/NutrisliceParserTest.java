package lunchmenu.nutrislice;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import java.io.IOException;
import java.io.InputStream;
import java.nio.charset.StandardCharsets;
import java.time.LocalDate;
import java.util.List;
import lunchmenu.menu.Allergen;
import lunchmenu.menu.DayStatus;
import lunchmenu.menu.Food;
import lunchmenu.menu.MenuDay;
import lunchmenu.menu.MenuSourceException;
import lunchmenu.menu.MenuWeek;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;

class NutrisliceParserTest {

    private static final LocalDate SUNDAY = LocalDate.of(2030, 3, 3);

    private final NutrisliceParser parser = new NutrisliceParser();

    @Test
    void readsANormalWeek() throws IOException {
        MenuWeek week = parser.parse(madeUpWeek(), SUNDAY);

        assertThat(week.startsOn()).isEqualTo(SUNDAY);
        assertThat(week.days()).hasSize(7);
        assertThat(week.days()).extracting(MenuDay::status).containsExactly(
                DayStatus.WEEKEND, DayStatus.MENU, DayStatus.CLOSED, DayStatus.CLOSED,
                DayStatus.NOT_POSTED, DayStatus.NOT_POSTED, DayStatus.WEEKEND);
    }

    @Test
    void groupsFoodsUnderTheirStationInMenuOrder() throws IOException {
        MenuDay monday = parser.parse(madeUpWeek(), SUNDAY).days().get(1);

        assertThat(monday.stations()).extracting(station -> station.name())
                .containsExactly("Sample Grill", "Sample Salad Bar");
        assertThat(monday.stations().get(0).foods()).extracting(Food::name)
                .containsExactly("Rocket Burger", "Comet Fries");
    }

    @Test
    void readsFoodDetailsAndTidiesText() throws IOException {
        Food burger = parser.parse(madeUpWeek(), SUNDAY).days().get(1).stations().get(0).foods().get(0);

        assertThat(burger).isEqualTo(new Food(
                "Rocket Burger", "A made-up burger for testing.", 410,
                List.of(Allergen.MILK, Allergen.WHEAT), List.of()));
    }

    @Test
    void keepsLabelsItDoesNotRecognizeSoNoWarningIsLost() throws IOException {
        Food fries = parser.parse(madeUpWeek(), SUNDAY).days().get(1).stations().get(0).foods().get(1);

        assertThat(fries.allergens()).containsExactly(Allergen.TREE_NUTS);
        assertThat(fries.otherLabels()).containsExactly("Mystery Label");
        assertThat(fries.calories()).isEqualTo(220);
    }

    @Test
    void keepsTheClosureReasonWhenThereIsOne() throws IOException {
        MenuWeek week = parser.parse(madeUpWeek(), SUNDAY);

        assertThat(week.days().get(2).note()).isEqualTo("Made-Up Day");
        assertThat(week.days().get(3).note()).isEmpty();
    }

    @Test
    void fillsInDaysTheSourceLeftOut() {
        MenuWeek week = parse("""
                {"days": [{"date": "2030-03-04"}, null]}
                """);

        assertThat(week.days()).hasSize(7);
        assertThat(week.days().get(1).status()).isEqualTo(DayStatus.NOT_POSTED);
    }

    @Test
    void survivesFoodsWithMissingDetails() {
        MenuWeek week = parse("""
                {"days": [{"date": "2030-03-04", "menu_items": [
                  null,
                  {"food": {"name": "Plain Planet"}},
                  {"food": {"name": "   "}},
                  {"food": {}},
                  {"food": {"name": "Odd Calories", "rounded_nutrition_info": {"calories": -5}, "icons": {"food_icons": [null, {"name": null}]}}}
                ]}]}
                """);

        assertThat(week.days().get(1).stations()).singleElement().satisfies(station -> {
            assertThat(station.name()).isEqualTo("Menu");
            assertThat(station.foods()).containsExactly(
                    new Food("Plain Planet", "", null, List.of(), List.of()),
                    new Food("Odd Calories", "", null, List.of(), List.of()));
        });
    }

    @Test
    void cutsVeryLongNames() {
        MenuWeek week = parse("""
                {"days": [{"date": "2030-03-04", "menu_items": [{"food": {"name": "%s"}}]}]}
                """.formatted("x".repeat(5000)));

        assertThat(week.days().get(1).stations().get(0).foods().get(0).name()).hasSize(201);
    }

    @ParameterizedTest
    @ValueSource(strings = {
        "",
        "null",
        "<html>Down for maintenance</html>",
        "{\"days\": [",
        "[]",
        "{}",
        "{\"days\": []}",
        "{\"days\": \"none\"}",
        "{\"days\": [{\"menu_items\": []}]}",
        "{\"days\": [{\"date\": \"tomorrow\"}]}",
        "{\"days\": [{\"date\": \"2030-04-01\"}]}",
    })
    void rejectsAnswersThatAreNotTheWeekWeAskedFor(String body) {
        assertThatThrownBy(() -> parse(body)).isInstanceOf(MenuSourceException.class);
    }

    private MenuWeek parse(String body) {
        return parser.parse(body.getBytes(StandardCharsets.UTF_8), SUNDAY);
    }

    private static byte[] madeUpWeek() throws IOException {
        try (InputStream file = NutrisliceParserTest.class.getResourceAsStream("/nutrislice/made-up-week.json")) {
            return file.readAllBytes();
        }
    }
}
