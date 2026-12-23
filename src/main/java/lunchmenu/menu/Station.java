package lunchmenu.menu;

import java.util.List;

/** A cafeteria station, such as Grill or Salad, and what it serves that day. */
public record Station(String name, List<Food> foods) {
}
