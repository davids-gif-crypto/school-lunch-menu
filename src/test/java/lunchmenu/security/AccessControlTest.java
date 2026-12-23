package lunchmenu.security;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.csrf;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.oidcLogin;

import java.net.URLDecoder;
import java.nio.charset.StandardCharsets;
import java.time.LocalDate;
import java.util.List;
import java.util.stream.IntStream;
import lunchmenu.menu.MenuSource;
import lunchmenu.menu.MenuWeek;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.context.TestConfiguration;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Primary;
import org.springframework.mock.web.MockHttpSession;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.web.servlet.assertj.MockMvcTester;

/** Checks who can see what in the real (not demo) app. */
@SpringBootTest(properties = "rate-limit.requests-per-minute=5")
@AutoConfigureMockMvc
@ActiveProfiles("fake-google")
class AccessControlTest {

    @TestConfiguration
    static class EmptyMenus {
        @Bean
        @Primary
        MenuSource emptyMenus() {
            return sunday -> new MenuWeek(sunday, List.of());
        }
    }

    @Autowired
    private MockMvcTester mvc;

    @ParameterizedTest
    @ValueSource(strings = {"/", "/index.html", "/app.js", "/anything-else"})
    void strangersAreSentToTheSignInPage(String path) {
        assertThat(mvc.get().uri(path)).hasStatus(302).redirectedUrl().endsWith("/login.html");
    }

    @ParameterizedTest
    @ValueSource(strings = {"/api/menu", "/api/menu?date=2030-03-04", "/api/menu/", "/api/other"})
    void strangersGetNoMenuData(String path) {
        assertThat(mvc.get().uri(path)).hasStatus(401).bodyText().isEmpty();
    }

    @ParameterizedTest
    @ValueSource(strings = {"/login.html", "/login.js", "/style.css", "/icon.svg", "/api/status"})
    void theSignInPageItselfIsOpen(String path) {
        assertThat(mvc.get().uri(path)).hasStatusOk();
    }

    @Test
    void signedInStudentsSeeTheMenu() {
        assertThat(mvc.get().uri("/api/menu").with(oidcLogin())).hasStatusOk();
        assertThat(mvc.get().uri("/").with(oidcLogin())).hasStatusOk();
    }

    @Test
    void signInAsksGoogleForASchoolAccountAndNothingExtra() {
        String location = mvc.get().uri("/oauth2/authorization/google").exchange()
                .getResponse().getHeader("Location");

        assertThat(URLDecoder.decode(location, StandardCharsets.UTF_8))
                .startsWith("https://accounts.google.com/")
                .contains("hd=school.example", "scope=openid email", "state=", "nonce=", "code_challenge=")
                .doesNotContain("profile", "test-secret");
    }

    @Test
    void signingOutNeedsTheSecretToken() {
        assertThat(mvc.post().uri("/logout").with(oidcLogin())).hasStatus(403);
        assertThat(mvc.post().uri("/logout").with(oidcLogin()).with(csrf())).hasStatus(302)
                .redirectedUrl().endsWith("/login.html?signed-out");
    }

    @Test
    void sendsProtectiveHeaders() {
        assertThat(mvc.get().uri("/login.html")).headers()
                .hasValue("X-Content-Type-Options", "nosniff")
                .hasValue("X-Frame-Options", "DENY")
                .hasValue("Referrer-Policy", "no-referrer")
                .hasHeaderSatisfying("Content-Security-Policy", policy -> assertThat(policy.get(0))
                        .contains("default-src 'none'", "script-src 'self'").doesNotContain("unsafe"));
    }

    @Test
    void oneBusyStudentIsSlowedDownWithoutAffectingOthers() {
        MockHttpSession busy = new MockHttpSession();
        MockHttpSession calm = new MockHttpSession();
        List<Integer> statuses = IntStream.range(0, 12)
                .mapToObj(i -> mvc.get().uri("/api/menu").session(busy).with(oidcLogin()).exchange()
                        .getResponse().getStatus())
                .toList();

        // The count restarts on the minute, so allow for that happening partway through.
        assertThat(statuses).startsWith(200, 200, 200, 200, 200).contains(429);
        assertThat(mvc.get().uri("/api/menu").session(calm).with(oidcLogin())).hasStatusOk();
    }

    @Test
    void usesTheRealDateRange() {
        LocalDate farAway = LocalDate.now().plusYears(1);
        assertThat(mvc.get().uri("/api/menu?date=" + farAway).with(oidcLogin())).hasStatus(400);
    }
}
