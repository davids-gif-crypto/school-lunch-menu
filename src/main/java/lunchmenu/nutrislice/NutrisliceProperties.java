package lunchmenu.nutrislice;

import java.net.URI;
import java.time.Duration;
import org.springframework.boot.context.properties.ConfigurationProperties;

/** Settings from application.properties that start with "nutrislice". */
@ConfigurationProperties("nutrislice")
public record NutrisliceProperties(
        URI baseUrl,
        String district,
        String school,
        String menuType,
        Duration timeout,
        int maxAttempts,
        Duration retryDelay) {
}
