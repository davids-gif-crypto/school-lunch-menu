package lunchmenu.menu;

/** The menu source did not give us a usable menu. */
public class MenuSourceException extends RuntimeException {

    public MenuSourceException(String message) {
        super(message);
    }

    public MenuSourceException(String message, Throwable cause) {
        super(message, cause);
    }
}
