package lunchmenu.security;

import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import org.springframework.security.core.Authentication;
import org.springframework.security.oauth2.client.OAuth2AuthorizedClient;
import org.springframework.security.oauth2.client.web.OAuth2AuthorizedClientRepository;

/**
 * Throws away Google's access token. Spring normally keeps it so an app can call Google later, but
 * we never do.
 */
class ForgetfulClientRepository implements OAuth2AuthorizedClientRepository {

    @Override
    public <T extends OAuth2AuthorizedClient> T loadAuthorizedClient(
            String registrationId, Authentication user, HttpServletRequest request) {
        return null;
    }

    @Override
    public void saveAuthorizedClient(OAuth2AuthorizedClient client, Authentication user,
            HttpServletRequest request, HttpServletResponse response) {
        // Nothing to keep
    }

    @Override
    public void removeAuthorizedClient(String registrationId, Authentication user,
            HttpServletRequest request, HttpServletResponse response) {
        // Nothing was kept
    }
}
