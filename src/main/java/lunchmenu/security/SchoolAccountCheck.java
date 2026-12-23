package lunchmenu.security;

import java.util.List;
import org.springframework.security.core.authority.SimpleGrantedAuthority;
import org.springframework.security.oauth2.client.oidc.userinfo.OidcUserRequest;
import org.springframework.security.oauth2.client.userinfo.OAuth2UserService;
import org.springframework.security.oauth2.core.OAuth2AuthenticationException;
import org.springframework.security.oauth2.core.OAuth2Error;
import org.springframework.security.oauth2.core.oidc.OidcIdToken;
import org.springframework.security.oauth2.core.oidc.user.DefaultOidcUser;
import org.springframework.security.oauth2.core.oidc.user.OidcUser;

/**
 * Lets in school accounts only, then forgets who they are.
 *
 * <p>By the time this runs, Spring has checked Google's signature on the token. We read one value,
 * {@code hd}, which is the school domain that manages the account. A personal Gmail account has no
 * {@code hd} at all. Comparing email addresses instead would be weaker, and Google warns against it.
 */
class SchoolAccountCheck implements OAuth2UserService<OidcUserRequest, OidcUser> {

    private final String allowedDomain;

    SchoolAccountCheck(String allowedDomain) {
        this.allowedDomain = allowedDomain;
    }

    @Override
    public OidcUser loadUser(OidcUserRequest request) {
        String domain = request.getIdToken().getClaimAsString("hd");
        if (!allowedDomain.equalsIgnoreCase(domain)) {
            throw new OAuth2AuthenticationException(new OAuth2Error("not_a_school_account"));
        }
        return someStudent();
    }

    /** The same nameless user for everyone, so no name, email or Google ID stays in memory. */
    private static OidcUser someStudent() {
        OidcIdToken emptyToken = OidcIdToken.withTokenValue("not-kept").claim("sub", "student").build();
        return new DefaultOidcUser(List.of(new SimpleGrantedAuthority("ROLE_STUDENT")), emptyToken);
    }
}
