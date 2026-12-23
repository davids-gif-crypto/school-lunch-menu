package lunchmenu.menu;

import java.time.Duration;
import java.time.ZoneId;
import org.springframework.boot.context.properties.ConfigurationProperties;

/** Settings from application.properties that start with "menu". */
@ConfigurationProperties("menu")
public record MenuProperties(ZoneId timeZone, Duration refreshAfter, Duration retryAfterFailure) {
}
