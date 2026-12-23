package lunchmenu.menu;

import java.util.List;

/**
 * One food on the menu.
 *
 * <p>An empty allergen list means the source gave no labels. It does not mean the food is safe.
 *
 * @param description may be empty
 * @param calories    null when the source did not say
 * @param otherLabels labels we do not recognize, shown to students as they came
 */
public record Food(
        String name,
        String description,
        Integer calories,
        List<Allergen> allergens,
        List<String> otherLabels) {
}
