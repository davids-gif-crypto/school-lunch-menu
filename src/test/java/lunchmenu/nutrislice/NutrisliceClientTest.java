package lunchmenu.nutrislice;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import com.sun.net.httpserver.HttpServer;
import java.io.IOException;
import java.net.InetAddress;
import java.net.InetSocketAddress;
import java.net.URI;
import java.nio.charset.StandardCharsets;
import java.time.Duration;
import java.time.LocalDate;
import java.util.List;
import java.util.concurrent.CopyOnWriteArrayList;
import java.util.concurrent.Executors;
import lunchmenu.menu.DayStatus;
import lunchmenu.menu.MenuSourceException;
import lunchmenu.menu.MenuWeek;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

/** Runs a tiny fake Nutrislice on this computer, so tests never touch the real one. */
class NutrisliceClientTest {

    private static final LocalDate SUNDAY = LocalDate.of(2030, 3, 3);
    private static final String GOOD_WEEK = """
            {"days": [{"date": "2030-03-04", "menu_items": [{"food": {"name": "Rocket Burger"}}]}]}
            """;

    private final List<String> requestedPaths = new CopyOnWriteArrayList<>();
    private HttpServer fakeNutrislice;
    private volatile Reply reply;

    /** What the fake server does for a given request number, starting at 1. */
    private interface Reply {
        Answer answer(int requestNumber) throws InterruptedException;
    }

    private record Answer(int status, byte[] body) {
        Answer(int status, String body) {
            this(status, body.getBytes(StandardCharsets.UTF_8));
        }
    }

    @BeforeEach
    void startFakeServer() throws IOException {
        fakeNutrislice = HttpServer.create(new InetSocketAddress(InetAddress.getLoopbackAddress(), 0), 0);
        fakeNutrislice.setExecutor(Executors.newVirtualThreadPerTaskExecutor());
        fakeNutrislice.createContext("/", exchange -> {
            requestedPaths.add(exchange.getRequestURI().getPath());
            try (exchange) {
                Answer answer = reply.answer(requestedPaths.size());
                exchange.sendResponseHeaders(answer.status(), answer.body().length);
                exchange.getResponseBody().write(answer.body());
            } catch (InterruptedException e) {
                Thread.currentThread().interrupt();
            }
        });
        fakeNutrislice.start();
    }

    @AfterEach
    void stopFakeServer() {
        fakeNutrislice.stop(0);
    }

    @Test
    void asksForTheRightWeekAndReadsIt() {
        reply = number -> new Answer(200, GOOD_WEEK);

        MenuWeek week = client().fetchWeek(SUNDAY);

        assertThat(week.days().get(1).status()).isEqualTo(DayStatus.MENU);
        assertThat(requestedPaths).containsExactly(
                "/menus/test-district/menu/api/weeks/school/test-school/menu-type/lunch/2030/03/03/");
    }

    @Test
    void triesAgainAfterAServerError() {
        reply = number -> number < 3 ? new Answer(503, "busy") : new Answer(200, GOOD_WEEK);

        assertThat(client().fetchWeek(SUNDAY).days()).hasSize(7);
        assertThat(requestedPaths).hasSize(3);
    }

    @Test
    void givesUpAfterTheLastAttempt() {
        reply = number -> new Answer(500, "broken");

        assertThatThrownBy(() -> client().fetchWeek(SUNDAY)).isInstanceOf(MenuSourceException.class);
        assertThat(requestedPaths).hasSize(3);
    }

    @Test
    void doesNotRetryWhenRetryingCannotHelp() {
        for (int status : new int[] {302, 404, 429}) {
            requestedPaths.clear();
            reply = number -> new Answer(status, "{}");

            assertThatThrownBy(() -> client().fetchWeek(SUNDAY))
                    .isInstanceOf(MenuSourceException.class)
                    .hasMessageContaining(String.valueOf(status));
            assertThat(requestedPaths).hasSize(1);
        }
    }

    @Test
    void stopsWaitingForASlowServer() {
        reply = number -> {
            Thread.sleep(5_000);
            return new Answer(200, GOOD_WEEK);
        };

        long start = System.nanoTime();
        assertThatThrownBy(() -> client().fetchWeek(SUNDAY)).isInstanceOf(MenuSourceException.class);
        assertThat(Duration.ofNanos(System.nanoTime() - start)).isLessThan(Duration.ofSeconds(4));
    }

    @Test
    void refusesAHugeAnswer() {
        reply = number -> new Answer(200, new byte[NutrisliceClient.MAX_BYTES + 1]);

        assertThatThrownBy(() -> client().fetchWeek(SUNDAY)).hasMessageContaining("too large");
    }

    @Test
    void reportsAnOutageWhenNothingIsListening() {
        fakeNutrislice.stop(0);

        assertThatThrownBy(() -> client().fetchWeek(SUNDAY)).isInstanceOf(MenuSourceException.class);
    }

    private NutrisliceClient client() {
        URI address = URI.create("http://127.0.0.1:" + fakeNutrislice.getAddress().getPort());
        return new NutrisliceClient(new NutrisliceProperties(
                address, "test-district", "test-school", "lunch",
                Duration.ofMillis(400), 3, Duration.ofMillis(10)));
    }
}
