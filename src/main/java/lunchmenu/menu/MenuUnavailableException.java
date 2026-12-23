package lunchmenu.menu;

/** The source is down and we have no saved copy to show instead. */
public class MenuUnavailableException extends RuntimeException {

    public MenuUnavailableException(Throwable cause) {
        super("No menu is available right now", cause);
    }
}
