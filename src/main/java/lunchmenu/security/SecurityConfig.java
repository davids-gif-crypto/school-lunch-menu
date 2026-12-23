package lunchmenu.security;

import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import java.io.IOException;
import java.time.Clock;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.context.annotation.Profile;
import org.springframework.http.HttpStatus;
import org.springframework.security.config.annotation.web.builders.HttpSecurity;
import org.springframework.security.oauth2.client.registration.ClientRegistrationRepository;
import org.springframework.security.oauth2.client.web.DefaultOAuth2AuthorizationRequestResolver;
import org.springframework.security.oauth2.client.web.OAuth2AuthorizationRequestCustomizers;
import org.springframework.security.oauth2.client.web.OAuth2AuthorizationRequestResolver;
import org.springframework.security.web.SecurityFilterChain;
import org.springframework.security.web.access.intercept.AuthorizationFilter;
import org.springframework.security.web.header.writers.ReferrerPolicyHeaderWriter.ReferrerPolicy;

/** Decides who can see what. */
@Configuration
class SecurityConfig {

    /** The browser may only load files from our own site, and no other site may frame ours. */
    private static final String CONTENT_POLICY = String.join("; ",
            "default-src 'none'",
            "script-src 'self'",
            "style-src 'self'",
            "img-src 'self'",
            "connect-src 'self'",
            "form-action 'self'",
            "base-uri 'none'",
            "frame-ancestors 'none'");

    private final RateLimitFilter rateLimit;

    SecurityConfig(@Value("${rate-limit.requests-per-minute}") int requestsPerMinute, Clock clock) {
        this.rateLimit = new RateLimitFilter(new RateLimiter(requestsPerMinute, clock));
    }

    /** The real app. Everything needs a school account except the sign-in page and status check. */
    @Bean
    @Profile("!demo")
    SecurityFilterChain schoolOnly(
            HttpSecurity http, SignInProperties signIn, ClientRegistrationRepository clients) throws Exception {
        protectBrowser(http);
        return http
                .authorizeHttpRequests(requests -> requests
                        .requestMatchers("/login.html", "/login.js", "/style.css", "/icon.svg", "/api/status", "/error")
                        .permitAll()
                        .anyRequest().authenticated())
                .oauth2Login(login -> login
                        .loginPage("/login.html")
                        .defaultSuccessUrl("/", true)
                        .failureUrl("/login.html?refused")
                        .authorizedClientRepository(new ForgetfulClientRepository())
                        .authorizationEndpoint(google -> google
                                .authorizationRequestResolver(askForSchoolAccount(clients, signIn.allowedDomain())))
                        .userInfoEndpoint(user -> user
                                .oidcUserService(new SchoolAccountCheck(signIn.allowedDomain()))))
                .logout(logout -> logout.logoutSuccessUrl("/login.html?signed-out"))
                .exceptionHandling(errors -> errors.authenticationEntryPoint(
                        (request, response, problem) -> askToSignIn(request, response)))
                .requestCache(cache -> cache.disable())
                .build();
    }

    /** Demo mode is open to everyone. That is safe because it only ever has made-up menus. */
    @Bean
    @Profile("demo")
    SecurityFilterChain openDemo(HttpSecurity http) throws Exception {
        protectBrowser(http);
        return http
                .authorizeHttpRequests(requests -> requests.anyRequest().permitAll())
                .build();
    }

    private void protectBrowser(HttpSecurity http) throws Exception {
        http
                .headers(headers -> headers
                        .contentSecurityPolicy(policy -> policy.policyDirectives(CONTENT_POLICY))
                        .referrerPolicy(referrer -> referrer.policy(ReferrerPolicy.NO_REFERRER)))
                // Requires a secret token on every POST, so another site cannot act for a student.
                .csrf(csrf -> csrf.spa())
                .addFilterAfter(rateLimit, AuthorizationFilter.class);
    }

    /** People go to the sign-in page. Our page's JavaScript gets a clear "401 not signed in". */
    private static void askToSignIn(HttpServletRequest request, HttpServletResponse response) throws IOException {
        if (request.getRequestURI().startsWith("/api/")) {
            response.setStatus(HttpStatus.UNAUTHORIZED.value());
        } else {
            response.sendRedirect("/login.html");
        }
    }

    /**
     * Asks Google to offer only school accounts. This is a convenience for students. The real check
     * is in SchoolAccountCheck, because anyone can edit a link in their own browser.
     */
    private static OAuth2AuthorizationRequestResolver askForSchoolAccount(
            ClientRegistrationRepository clients, String domain) {
        var resolver = new DefaultOAuth2AuthorizationRequestResolver(clients, "/oauth2/authorization");
        resolver.setAuthorizationRequestCustomizer(OAuth2AuthorizationRequestCustomizers.withPkce()
                .andThen(request -> request.additionalParameters(parameters -> {
                    parameters.put("hd", domain);
                    parameters.put("prompt", "select_account");
                })));
        return resolver;
    }
}
