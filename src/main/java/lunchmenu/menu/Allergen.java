package lunchmenu.menu;

import com.fasterxml.jackson.annotation.JsonValue;
import java.util.Arrays;
import java.util.Optional;

/** The nine allergens the menu source labels. */
public enum Allergen {
    MILK("Milk"),
    EGG("Egg"),
    WHEAT("Wheat"),
    SOY("Soy"),
    PEANUTS("Peanuts"),
    TREE_NUTS("Tree Nuts"),
    FISH("Fish"),
    SHELLFISH("Shellfish"),
    SESAME("Sesame");

    private final String label;

    Allergen(String label) {
        this.label = label;
    }

    /** The name people see. JSON uses it too. */
    @JsonValue
    public String label() {
        return label;
    }

    /** Finds an allergen by its label, ignoring upper and lower case. */
    public static Optional<Allergen> fromLabel(String label) {
        return Arrays.stream(values())
                .filter(allergen -> allergen.label.equalsIgnoreCase(label))
                .findFirst();
    }
}
