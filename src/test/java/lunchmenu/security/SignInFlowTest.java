package lunchmenu.security;

import static org.assertj.core.api.Assertions.assertThat;

import com.nimbusds.jose.JWSAlgorithm;
import com.nimbusds.jose.JWSHeader;
import com.nimbusds.jose.crypto.RSASSASigner;
import com.nimbusds.jose.jwk.JWKSet;
import com.nimbusds.jose.jwk.RSAKey;
import com.nimbusds.jose.jwk.gen.RSAKeyGenerator;
import com.nimbusds.jwt.JWTClaimsSet;
import com.nimbusds.jwt.SignedJWT;
import com.sun.net.httpserver.HttpServer;
import java.net.CookieManager;
import java.net.InetAddress;
import java.net.InetSocketAddress;
import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.nio.charset.StandardCharsets;
import java.time.Instant;
import java.util.Date;
import java.util.List;
import lunchmenu.menu.MenuSource;
import lunchmenu.menu.MenuWeek;
import org.junit.jupiter.api.AfterAll;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.context.TestConfiguration;
import org.springframework.boot.test.web.server.LocalServerPort;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Primary;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.context.DynamicPropertyRegistry;
import org.springframework.test.context.DynamicPropertySource;
import org.springframework.web.util.UriComponentsBuilder;

/**
 * Walks through a whole sign-in, over real HTTP, against a fake Google on this computer. The fake
 * signs its tokens with its own key, the way the real Google does.
 */
@SpringBootTest(webEnvironment = SpringBootTest.WebEnvironment.RANDOM_PORT)
@ActiveProfiles("fake-google")
class SignInFlowTest {

    private static final RSAKey GOOGLE_KEY = newKey();
    private static final RSAKey ATTACKER_KEY = newKey();
    private static final HttpServer FAKE_GOOGLE = startFakeGoogle();

    /** The signed token the fake Google hands out next. */
    private static volatile String nextToken;

    @TestConfiguration
    static class EmptyMenus {
        @Bean
        @Primary
        MenuSource emptyMenus() {
            return sunday -> new MenuWeek(sunday, List.of());
        }
    }

    @DynamicPropertySource
    static void useFakeGoogle(DynamicPropertyRegistry properties) {
        String address = "http://127.0.0.1:" + FAKE_GOOGLE.getAddress().getPort();
        String google = "spring.security.oauth2.client.provider.google.";
        properties.add(google + "token-uri", () -> address + "/token");
        properties.add(google + "jwk-set-uri", () -> address + "/keys");
        // The test browser uses plain HTTP, so the cookie cannot be HTTPS-only here.
        properties.add("server.servlet.session.cookie.secure", () -> "false");
    }

    @LocalServerPort
    private int port;

    private HttpClient browser;

    @BeforeEach
    void openAFreshBrowser() {
        browser = HttpClient.newBuilder().cookieHandler(new CookieManager()).build();
    }

    @AfterAll
    static void stopFakeGoogle() {
        FAKE_GOOGLE.stop(0);
    }

    @Test
    void aSchoolAccountGetsIn() throws Exception {
        assertThat(get("/api/menu").statusCode()).isEqualTo(401);

        HttpResponse<String> result = signIn(claims("school.example"), GOOGLE_KEY);

        assertThat(result.headers().firstValue("Location")).hasValue("/");
        assertThat(get("/api/menu").statusCode()).isEqualTo(200);
    }

    @Test
    void signingOutEndsTheSession() throws Exception {
        signIn(claims("school.example"), GOOGLE_KEY);
        String token = get("/").headers().allValues("Set-Cookie").stream()
                .filter(cookie -> cookie.startsWith("XSRF-TOKEN="))
                .map(cookie -> cookie.substring("XSRF-TOKEN=".length(), cookie.indexOf(';')))
                .findFirst().orElseGet(this::savedCsrfToken);

        HttpRequest signOut = HttpRequest.newBuilder(address("/logout"))
                .header("X-XSRF-TOKEN", token).POST(HttpRequest.BodyPublishers.noBody()).build();
        assertThat(browser.send(signOut, HttpResponse.BodyHandlers.ofString()).statusCode()).isEqualTo(302);

        assertThat(get("/api/menu").statusCode()).isEqualTo(401);
    }

    @Test
    void aPersonalGmailAccountIsRefused() throws Exception {
        assertRefused(claims(null), GOOGLE_KEY);
    }

    @Test
    void anotherSchoolIsRefusedEvenWithASimilarName() throws Exception {
        assertRefused(claims("other.example"), GOOGLE_KEY);
        assertRefused(claims("school.example.evil.example"), GOOGLE_KEY);
        assertRefused(claims("notschool.example"), GOOGLE_KEY);
    }

    @Test
    void aForgedTokenIsRefused() throws Exception {
        assertRefused(claims("school.example"), ATTACKER_KEY);
    }

    @Test
    void aTokenMeantForAnotherAppIsRefused() throws Exception {
        assertRefused(claims("school.example").audience("some-other-app"), GOOGLE_KEY);
    }

    @Test
    void anExpiredTokenIsRefused() throws Exception {
        assertRefused(claims("school.example").expirationTime(Date.from(Instant.now().minusSeconds(600))), GOOGLE_KEY);
    }

    private void assertRefused(JWTClaimsSet.Builder claims, RSAKey key) throws Exception {
        openAFreshBrowser();
        HttpResponse<String> result = signIn(claims, key);

        assertThat(result.headers().firstValue("Location")).hasValue("/login.html?refused");
        assertThat(get("/api/menu").statusCode()).isEqualTo(401);
    }

    /** Clicks "sign in", then comes back from Google the way a browser would. */
    private HttpResponse<String> signIn(JWTClaimsSet.Builder claims, RSAKey key) throws Exception {
        String toGoogle = get("/oauth2/authorization/google").headers().firstValue("Location").orElseThrow();
        var parameters = UriComponentsBuilder.fromUriString(toGoogle).build().getQueryParams();
        SignedJWT token = new SignedJWT(
                new JWSHeader.Builder(JWSAlgorithm.RS256).keyID(GOOGLE_KEY.getKeyID()).build(),
                claims.claim("nonce", decode(parameters.getFirst("nonce"))).build());
        token.sign(new RSASSASigner(key));
        nextToken = token.serialize();
        return get("/login/oauth2/code/google?code=pretend-code&state=" + parameters.getFirst("state"));
    }

    private static JWTClaimsSet.Builder claims(String schoolDomain) {
        return new JWTClaimsSet.Builder()
                .issuer("https://accounts.google.com")
                .audience("test-client")
                .subject("1234567890")
                .claim("email", "made.up.student@school.example")
                .claim("hd", schoolDomain)
                .issueTime(new Date())
                .expirationTime(Date.from(Instant.now().plusSeconds(300)));
    }

    private HttpResponse<String> get(String path) throws Exception {
        return browser.send(HttpRequest.newBuilder(address(path)).build(), HttpResponse.BodyHandlers.ofString());
    }

    private URI address(String path) {
        return URI.create("http://127.0.0.1:" + port + path);
    }

    private String savedCsrfToken() {
        return ((CookieManager) browser.cookieHandler().orElseThrow()).getCookieStore().getCookies().stream()
                .filter(cookie -> cookie.getName().equals("XSRF-TOKEN")).findFirst().orElseThrow().getValue();
    }

    private static String decode(String value) {
        return java.net.URLDecoder.decode(value, StandardCharsets.UTF_8);
    }

    private static RSAKey newKey() {
        try {
            return new RSAKeyGenerator(2048).keyID("fake-google-key").generate();
        } catch (Exception e) {
            throw new IllegalStateException(e);
        }
    }

    private static HttpServer startFakeGoogle() {
        try {
            HttpServer server = HttpServer.create(new InetSocketAddress(InetAddress.getLoopbackAddress(), 0), 0);
            server.createContext("/", exchange -> {
                String body = exchange.getRequestURI().getPath().equals("/keys")
                        ? new JWKSet(GOOGLE_KEY.toPublicJWK()).toString()
                        : """
                          {"access_token": "pretend", "token_type": "Bearer", "expires_in": 300, "id_token": "%s"}
                          """.formatted(nextToken);
                byte[] bytes = body.getBytes(StandardCharsets.UTF_8);
                exchange.getResponseHeaders().add("Content-Type", "application/json");
                exchange.sendResponseHeaders(200, bytes.length);
                exchange.getResponseBody().write(bytes);
                exchange.close();
            });
            server.start();
            return server;
        } catch (Exception e) {
            throw new IllegalStateException(e);
        }
    }
}
