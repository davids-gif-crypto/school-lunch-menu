package lunchmenu.storage;

import java.time.DateTimeException;
import java.time.Instant;
import java.time.LocalDate;
import java.util.Optional;
import lunchmenu.menu.MenuStore;
import lunchmenu.menu.MenuWeek;
import lunchmenu.menu.SavedWeek;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.stereotype.Repository;
import tools.jackson.core.JacksonException;
import tools.jackson.databind.json.JsonMapper;

/**
 * Saves menus in a SQLite file.
 *
 * <p>Every value goes in through a named parameter such as {@code :startsOn}. The database never
 * treats those values as SQL, which prevents SQL injection.
 */
@Repository
public class SqliteMenuStore implements MenuStore {

    private static final Logger log = LoggerFactory.getLogger(SqliteMenuStore.class);
    private static final int WEEKS_TO_KEEP = 8;

    private final JdbcClient database;
    private final JsonMapper json;

    public SqliteMenuStore(JdbcClient database, JsonMapper json) {
        this.database = database;
        this.json = json;
    }

    @Override
    public Optional<SavedWeek> find(LocalDate sunday) {
        return database.sql("SELECT menu_json, saved_at FROM saved_week WHERE starts_on = :startsOn")
                .param("startsOn", sunday.toString())
                .query((row, number) -> new Row(row.getString("menu_json"), row.getString("saved_at")))
                .optional()
                .flatMap(this::read);
    }

    @Override
    public void save(SavedWeek saved) {
        LocalDate sunday = saved.week().startsOn();
        database.sql("""
                        INSERT INTO saved_week (starts_on, menu_json, saved_at)
                        VALUES (:startsOn, :menuJson, :savedAt)
                        ON CONFLICT (starts_on) DO UPDATE
                        SET menu_json = excluded.menu_json, saved_at = excluded.saved_at
                        """)
                .param("startsOn", sunday.toString())
                .param("menuJson", json.writeValueAsString(saved.week()))
                .param("savedAt", saved.savedAt().toString())
                .update();
        database.sql("DELETE FROM saved_week WHERE starts_on < :oldest")
                .param("oldest", sunday.minusWeeks(WEEKS_TO_KEEP).toString())
                .update();
    }

    /** A damaged row counts as "nothing saved", so the app downloads that week again. */
    private Optional<SavedWeek> read(Row row) {
        try {
            MenuWeek week = json.readValue(row.menuJson(), MenuWeek.class);
            return Optional.of(new SavedWeek(week, Instant.parse(row.savedAt())));
        } catch (JacksonException | DateTimeException e) {
            log.warn("Ignoring a saved menu that cannot be read: {}", e.getClass().getSimpleName());
            return Optional.empty();
        }
    }

    private record Row(String menuJson, String savedAt) {
    }
}
