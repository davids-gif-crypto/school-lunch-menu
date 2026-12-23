package lunchmenu.storage;

import static org.assertj.core.api.Assertions.assertThat;

import java.nio.file.Path;
import java.time.Instant;
import java.time.LocalDate;
import java.util.List;
import lunchmenu.menu.Allergen;
import lunchmenu.menu.Food;
import lunchmenu.menu.MenuDay;
import lunchmenu.menu.MenuWeek;
import lunchmenu.menu.SavedWeek;
import lunchmenu.menu.Station;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import org.springframework.core.io.ClassPathResource;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.jdbc.datasource.DriverManagerDataSource;
import org.springframework.jdbc.datasource.init.ResourceDatabasePopulator;
import tools.jackson.databind.json.JsonMapper;

/** Uses a real SQLite file in a temporary folder. */
class SqliteMenuStoreTest {

    private static final LocalDate SUNDAY = LocalDate.of(2030, 3, 3);
    private static final Instant NOON = Instant.parse("2030-03-04T17:00:00Z");

    @TempDir
    Path folder;

    private JdbcClient database;
    private SqliteMenuStore store;

    @BeforeEach
    void createDatabase() {
        DriverManagerDataSource file = new DriverManagerDataSource("jdbc:sqlite:" + folder.resolve("test.db"));
        new ResourceDatabasePopulator(new ClassPathResource("schema.sql")).execute(file);
        database = JdbcClient.create(file);
        store = new SqliteMenuStore(database, new JsonMapper());
    }

    @Test
    void returnsExactlyWhatWasSaved() {
        SavedWeek saved = week(SUNDAY, "Robert'); DROP TABLE saved_week;--", NOON);

        store.save(saved);

        assertThat(store.find(SUNDAY)).contains(saved);
    }

    @Test
    void findsNothingForAWeekThatWasNeverSaved() {
        assertThat(store.find(SUNDAY)).isEmpty();
    }

    @Test
    void replacesTheOlderCopyOfAWeek() {
        store.save(week(SUNDAY, "Old Soup", NOON));
        SavedWeek newer = week(SUNDAY, "New Soup", NOON.plusSeconds(60));
        store.save(newer);

        assertThat(store.find(SUNDAY)).contains(newer);
        assertThat(rowCount()).isEqualTo(1);
    }

    @Test
    void ignoresADamagedRow() {
        store.save(week(SUNDAY, "Soup", NOON));
        database.sql("UPDATE saved_week SET menu_json = '{broken'").update();

        assertThat(store.find(SUNDAY)).isEmpty();
    }

    @Test
    void deletesOldWeeks() {
        store.save(week(SUNDAY.minusWeeks(9), "Ancient Soup", NOON));
        store.save(week(SUNDAY, "Soup", NOON));

        assertThat(rowCount()).isEqualTo(1);
    }

    private int rowCount() {
        return database.sql("SELECT COUNT(*) FROM saved_week").query(Integer.class).single();
    }

    private static SavedWeek week(LocalDate sunday, String foodName, Instant savedAt) {
        Food food = new Food(foodName, "Made up", null, List.of(Allergen.TREE_NUTS), List.of("Mystery Label"));
        MenuDay monday = new MenuDay(sunday.plusDays(1), false, "", List.of(new Station("Sample", List.of(food))));
        return new SavedWeek(new MenuWeek(sunday, List.of(monday)), savedAt);
    }
}
