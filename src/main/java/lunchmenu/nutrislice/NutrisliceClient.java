package lunchmenu.nutrislice;

import java.io.IOException;
import java.net.http.HttpClient;
import java.time.Duration;
import java.time.LocalDate;
import lunchmenu.menu.MenuSource;
import lunchmenu.menu.MenuSourceException;
import lunchmenu.menu.MenuWeek;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.context.annotation.Profile;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpStatusCode;
import org.springframework.http.MediaType;
import org.springframework.http.client.ClientHttpResponse;
import org.springframework.http.client.JdkClientHttpRequestFactory;
import org.springframework.stereotype.Component;
import org.springframework.web.client.ResourceAccessException;
import org.springframework.web.client.RestClient;

/** Downloads menus from Nutrislice. This is the only class that talks to another website. */
@Component
@Profile("!demo")
public class NutrisliceClient implements MenuSource {

    /** A normal week is under 1 MB. Refusing much bigger answers protects our memory. */
    static final int MAX_BYTES = 5 * 1024 * 1024;

    private static final Logger log = LoggerFactory.getLogger(NutrisliceClient.class);
    private static final String WEEK_PATH =
            "/menus/{district}/menu/api/weeks/school/{school}/menu-type/{type}/{year}/{month}/{day}/";

    private final NutrisliceProperties settings;
    private final NutrisliceParser parser = new NutrisliceParser();
    private final RestClient http;

    public NutrisliceClient(NutrisliceProperties settings) {
        this.settings = settings;
        HttpClient httpClient = HttpClient.newBuilder().connectTimeout(settings.timeout()).build();
        JdkClientHttpRequestFactory requests = new JdkClientHttpRequestFactory(httpClient);
        requests.setReadTimeout(settings.timeout());
        this.http = RestClient.builder()
                .baseUrl(settings.baseUrl())
                .requestFactory(requests)
                .defaultHeader(HttpHeaders.USER_AGENT, "lunch-menu-app")
                .build();
    }

    /** Tries again after short-lived problems, waiting a little longer each time. */
    @Override
    public MenuWeek fetchWeek(LocalDate sunday) {
        for (int attempt = 1; ; attempt++) {
            try {
                return parser.parse(download(sunday), sunday);
            } catch (TemporaryProblem | ResourceAccessException e) {
                log.warn("Nutrislice attempt {} of {} failed: {}",
                        attempt, settings.maxAttempts(), e.getMessage());
                if (attempt >= settings.maxAttempts()) {
                    throw new MenuSourceException("Nutrislice is not responding", e);
                }
                pause(settings.retryDelay().multipliedBy(attempt));
            }
        }
    }

    private byte[] download(LocalDate sunday) {
        return http.get()
                .uri(WEEK_PATH, settings.district(), settings.school(), settings.menuType(),
                        sunday.getYear(),
                        "%02d".formatted(sunday.getMonthValue()),
                        "%02d".formatted(sunday.getDayOfMonth()))
                .accept(MediaType.APPLICATION_JSON)
                .exchange((request, response) -> readBody(response));
    }

    private static byte[] readBody(ClientHttpResponse response) throws IOException {
        HttpStatusCode status = response.getStatusCode();
        if (status.is5xxServerError()) {
            throw new TemporaryProblem("server error " + status.value());
        }
        // Everything else, such as 404 (not found) or 429 (slow down), will not improve by retrying.
        if (status.value() != 200) {
            throw new MenuSourceException("Nutrislice answered with status " + status.value());
        }
        byte[] body = response.getBody().readNBytes(MAX_BYTES + 1);
        if (body.length > MAX_BYTES) {
            throw new MenuSourceException("Nutrislice sent a menu that is too large");
        }
        return body;
    }

    private static void pause(Duration duration) {
        try {
            Thread.sleep(duration);
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
            throw new MenuSourceException("Stopped while waiting to retry", e);
        }
    }

    /** A problem that may go away if we try again. */
    private static class TemporaryProblem extends RuntimeException {
        TemporaryProblem(String message) {
            super(message);
        }
    }
}
