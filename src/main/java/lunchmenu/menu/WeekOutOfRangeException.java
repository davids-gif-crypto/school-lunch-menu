package lunchmenu.menu;

/** Someone asked for a week too far in the past or future. */
public class WeekOutOfRangeException extends RuntimeException {

    public WeekOutOfRangeException() {
        super("That week is outside the range we show");
    }
}
