package lunchmenu.security;

import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.context.annotation.Profile;

/**
 * Settings that start with "sign-in".
 *
 * @param allowedDomain the school's Google domain, for example school.example
 */
@Profile("!demo")
@ConfigurationProperties("sign-in")
public record SignInProperties(String allowedDomain) {

    /** Stops the app at startup rather than letting it run with sign-in half configured. */
    public SignInProperties {
        if (allowedDomain == null || !allowedDomain.matches("[A-Za-z0-9-]+(\\.[A-Za-z0-9-]+)+")) {
            throw new IllegalArgumentException(
                    "ALLOWED_DOMAIN must be the school's Google domain, such as school.example");
        }
    }
}
