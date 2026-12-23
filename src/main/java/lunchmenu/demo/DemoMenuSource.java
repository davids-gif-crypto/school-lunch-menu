package lunchmenu.demo;

import static lunchmenu.menu.Allergen.EGG;
import static lunchmenu.menu.Allergen.FISH;
import static lunchmenu.menu.Allergen.MILK;
import static lunchmenu.menu.Allergen.SESAME;
import static lunchmenu.menu.Allergen.SOY;
import static lunchmenu.menu.Allergen.WHEAT;

import java.time.Clock;
import java.time.DayOfWeek;
import java.time.LocalDate;
import java.time.temporal.ChronoUnit;
import java.util.ArrayList;
import java.util.List;
import lunchmenu.menu.Allergen;
import lunchmenu.menu.Food;
import lunchmenu.menu.MenuDay;
import lunchmenu.menu.MenuProperties;
import lunchmenu.menu.MenuSource;
import lunchmenu.menu.MenuWeek;
import lunchmenu.menu.Station;
import org.springframework.context.annotation.Profile;
import org.springframework.stereotype.Component;

/**
 * Made-up menus for people without school access. Never contacts Nutrislice.
 *
 * <p>Next Monday is always a holiday, and menus stop after two weeks, so every message can be seen.
 */
@Component
@Profile("demo")
public class DemoMenuSource implements MenuSource {

    private static final List<Food> MAINS = List.of(
            food("Galaxy Grilled Cheese", "Melted cheese on toasted star-shaped bread.", 380, MILK, WHEAT),
            food("Rocket Tacos", "Two corn tortillas with seasoned beans and salsa.", 340),
            food("Meteor Meatballs", "Turkey meatballs in tomato sauce over noodles.", 450, EGG, WHEAT),
            food("Orbit Stir-Fry", "Vegetables and tofu over brown rice.", 360, SOY, SESAME),
            food("Friday Fish Launch", "Crispy baked fish on a soft bun.", 410, FISH, WHEAT));
    private static final List<Food> SIDES = List.of(
            food("Comet Corn", "Roasted corn with a little pepper.", 90),
            food("Saturn Onion Rings", "Oven-baked and crunchy.", 210, WHEAT),
            food("Asteroid Potatoes", "Small roasted potatoes with herbs.", 140),
            food("Nebula Noodle Soup", "Vegetable broth with tiny noodles.", 120, WHEAT, EGG),
            food("Eclipse Black Beans", "Slow-cooked and mildly spiced.", 130));
    private static final List<Food> SALAD_BAR = List.of(
            food("Moon Greens", "Mixed lettuce with cucumber.", 25),
            food("Crater Croutons", "Crunchy toasted bread cubes.", 60, WHEAT),
            food("Launchpad Ranch", "Creamy dressing.", 110, MILK, EGG));
    private static final List<Food> DRINKS = List.of(
            food("Milky Way Milk", "Low-fat milk.", 100, MILK),
            food("Space Water", "", 0));

    private final Clock clock;
    private final MenuProperties settings;

    public DemoMenuSource(Clock clock, MenuProperties settings) {
        this.clock = clock;
        this.settings = settings;
    }

    @Override
    public MenuWeek fetchWeek(LocalDate sunday) {
        LocalDate today = LocalDate.now(clock.withZone(settings.timeZone()));
        long daysAhead = ChronoUnit.DAYS.between(today, sunday);
        boolean nextWeek = daysAhead > 0 && daysAhead <= 7;
        boolean posted = daysAhead <= 14;

        List<MenuDay> days = new ArrayList<>();
        for (int i = 0; i < 7; i++) {
            LocalDate date = sunday.plusDays(i);
            boolean schoolDay = i >= 1 && i <= 5;
            boolean holiday = nextWeek && date.getDayOfWeek() == DayOfWeek.MONDAY;
            if (holiday) {
                days.add(new MenuDay(date, true, "Demo Holiday", List.of()));
            } else if (schoolDay && posted) {
                days.add(new MenuDay(date, false, "", stationsFor(i - 1)));
            } else {
                days.add(new MenuDay(date, false, "", List.of()));
            }
        }
        return new MenuWeek(sunday, days);
    }

    private static List<Station> stationsFor(int day) {
        return List.of(
                new Station("Mission Control Mains", List.of(MAINS.get(day), MAINS.get((day + 2) % 5))),
                new Station("Side Orbit", List.of(SIDES.get(day), SIDES.get((day + 1) % 5))),
                new Station("Salad Station", SALAD_BAR),
                new Station("Drinks", DRINKS));
    }

    private static Food food(String name, String description, int calories, Allergen... allergens) {
        return new Food(name, description, calories, List.of(allergens), List.of());
    }
}
