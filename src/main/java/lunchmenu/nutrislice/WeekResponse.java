package lunchmenu.nutrislice;

import java.util.List;

/**
 * The parts of Nutrislice's JSON that we use. Fields we do not list are ignored.
 *
 * <p>Any field can be null, because we do not control this data. Java names such as
 * {@code menuItems} match JSON names such as {@code menu_items}.
 */
record WeekResponse(List<Day> days) {

    record Day(String date, List<Item> menuItems) {
    }

    /** A line on the menu: a station heading, a holiday marker or a food. */
    record Item(
            Integer position,
            String text,
            Boolean isSectionTitle,
            Boolean isStationHeader,
            Boolean isHoliday,
            FoodItem food) {
    }

    record FoodItem(String name, String description, Nutrition roundedNutritionInfo, Icons icons) {
    }

    record Nutrition(Double calories) {
    }

    record Icons(List<Icon> foodIcons) {
    }

    record Icon(String name) {
    }
}
