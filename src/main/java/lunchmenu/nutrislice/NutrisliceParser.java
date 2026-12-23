package lunchmenu.nutrislice;

import java.time.DateTimeException;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.TreeMap;
import lunchmenu.menu.Allergen;
import lunchmenu.menu.Food;
import lunchmenu.menu.MenuDay;
import lunchmenu.menu.MenuSourceException;
import lunchmenu.menu.MenuWeek;
import lunchmenu.menu.Station;
import tools.jackson.core.JacksonException;
import tools.jackson.databind.PropertyNamingStrategies;
import tools.jackson.databind.json.JsonMapper;

/**
 * Turns Nutrislice's JSON into our own menu objects and checks it on the way in.
 *
 * <p>If the overall shape is wrong we reject the whole week, so a broken answer never replaces a
 * good saved menu. If one food is incomplete we skip or tidy just that food.
 */
class NutrisliceParser {

    private static final int DAYS_IN_WEEK = 7;
    private static final int MAX_NAME_LENGTH = 200;
    private static final int MAX_DESCRIPTION_LENGTH = 1000;
    private static final int MAX_CALORIES = 5000;
    private static final String DEFAULT_STATION = "Menu";

    private final JsonMapper json = JsonMapper.builder()
            .propertyNamingStrategy(PropertyNamingStrategies.SNAKE_CASE)
            .build();

    MenuWeek parse(byte[] body, LocalDate sunday) {
        WeekResponse response;
        try {
            response = json.readValue(body, WeekResponse.class);
        } catch (JacksonException e) {
            throw new MenuSourceException("Nutrislice sent something that is not a menu", e);
        }
        if (response == null || response.days() == null || response.days().isEmpty()) {
            throw new MenuSourceException("Nutrislice sent a menu with no days");
        }

        Map<LocalDate, MenuDay> daysByDate = new TreeMap<>();
        for (int i = 0; i < DAYS_IN_WEEK; i++) {
            LocalDate date = sunday.plusDays(i);
            daysByDate.put(date, new MenuDay(date, false, "", List.of()));
        }
        for (WeekResponse.Day day : withoutNulls(response.days())) {
            LocalDate date = parseDate(day.date());
            if (!daysByDate.containsKey(date)) {
                throw new MenuSourceException("Nutrislice sent a different week than we asked for");
            }
            daysByDate.put(date, toMenuDay(date, day));
        }
        return new MenuWeek(sunday, List.copyOf(daysByDate.values()));
    }

    private static LocalDate parseDate(String text) {
        try {
            return LocalDate.parse(Objects.requireNonNullElse(text, ""));
        } catch (DateTimeException e) {
            throw new MenuSourceException("Nutrislice sent a day without a valid date", e);
        }
    }

    /** Walks down the menu in order. Each heading starts a new station for the foods below it. */
    private static MenuDay toMenuDay(LocalDate date, WeekResponse.Day day) {
        List<WeekResponse.Item> items = new ArrayList<>(withoutNulls(day.menuItems()));
        items.sort(Comparator.comparing(
                WeekResponse.Item::position, Comparator.nullsLast(Comparator.naturalOrder())));

        boolean closed = false;
        String note = "";
        String stationName = DEFAULT_STATION;
        List<Food> foods = new ArrayList<>();
        List<Station> stations = new ArrayList<>();

        for (WeekResponse.Item item : items) {
            if (isTrue(item.isHoliday())) {
                closed = true;
                note = clean(item.text(), MAX_NAME_LENGTH);
            } else if (isTrue(item.isSectionTitle()) || isTrue(item.isStationHeader())) {
                addStation(stations, stationName, foods);
                foods = new ArrayList<>();
                String heading = clean(item.text(), MAX_NAME_LENGTH);
                stationName = heading.isEmpty() ? DEFAULT_STATION : heading;
            } else if (item.food() != null) {
                Food food = toFood(item.food());
                if (!food.name().isEmpty()) {
                    foods.add(food);
                }
            }
        }
        addStation(stations, stationName, foods);
        return new MenuDay(date, closed, note, List.copyOf(stations));
    }

    private static void addStation(List<Station> stations, String name, List<Food> foods) {
        if (!foods.isEmpty()) {
            stations.add(new Station(name, List.copyOf(foods)));
        }
    }

    private static Food toFood(WeekResponse.FoodItem food) {
        List<Allergen> allergens = new ArrayList<>();
        List<String> otherLabels = new ArrayList<>();
        List<WeekResponse.Icon> icons = food.icons() == null ? null : food.icons().foodIcons();
        for (WeekResponse.Icon icon : withoutNulls(icons)) {
            String label = clean(icon.name(), MAX_NAME_LENGTH);
            // An unknown label is kept and shown. Dropping it could hide a new allergen.
            Allergen.fromLabel(label).ifPresentOrElse(allergens::add, () -> {
                if (!label.isEmpty()) {
                    otherLabels.add(label);
                }
            });
        }
        return new Food(
                clean(food.name(), MAX_NAME_LENGTH),
                clean(food.description(), MAX_DESCRIPTION_LENGTH),
                toCalories(food.roundedNutritionInfo()),
                allergens.stream().distinct().sorted().toList(),
                otherLabels.stream().distinct().toList());
    }

    private static Integer toCalories(WeekResponse.Nutrition nutrition) {
        if (nutrition == null || nutrition.calories() == null) {
            return null;
        }
        double calories = nutrition.calories();
        boolean believable = calories >= 0 && calories <= MAX_CALORIES;
        return believable ? (int) Math.round(calories) : null;
    }

    /** Trims, turns line breaks and repeated spaces into one space, and cuts very long text. */
    private static String clean(String text, int maxLength) {
        if (text == null) {
            return "";
        }
        String tidy = text.replaceAll("[\\s\\p{Cntrl}\\u00A0]+", " ").trim();
        return tidy.length() <= maxLength ? tidy : tidy.substring(0, maxLength).trim() + "…";
    }

    private static boolean isTrue(Boolean value) {
        return Boolean.TRUE.equals(value);
    }

    private static <T> List<T> withoutNulls(List<T> list) {
        return list == null ? List.of() : list.stream().filter(Objects::nonNull).toList();
    }
}
