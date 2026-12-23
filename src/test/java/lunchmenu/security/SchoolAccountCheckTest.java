package lunchmenu.security;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.BDDMockito.given;
import static org.mockito.Mockito.mock;

import org.junit.jupiter.api.Test;
import org.springframework.security.oauth2.client.oidc.userinfo.OidcUserRequest;
import org.springframework.security.oauth2.core.oidc.OidcIdToken;
import org.springframework.security.oauth2.core.oidc.user.OidcUser;

class SchoolAccountCheckTest {

    @Test
    void forgetsWhoSignedIn() {
        OidcUserRequest request = mock(OidcUserRequest.class);
        given(request.getIdToken()).willReturn(OidcIdToken.withTokenValue("original-token")
                .subject("1234567890")
                .claim("email", "made.up.student@school.example")
                .claim("hd", "school.example")
                .build());

        OidcUser user = new SchoolAccountCheck("school.example").loadUser(request);

        assertThat(user.getEmail()).isNull();
        assertThat(user.getName()).isEqualTo("student");
        assertThat(user.getAttributes()).containsOnlyKeys("sub");
        assertThat(user.getIdToken().getTokenValue()).isEqualTo("not-kept");
    }
}
