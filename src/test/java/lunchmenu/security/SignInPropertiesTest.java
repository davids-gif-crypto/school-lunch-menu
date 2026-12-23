package lunchmenu.security;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatIllegalArgumentException;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.NullSource;
import org.junit.jupiter.params.provider.ValueSource;

class SignInPropertiesTest {

    @Test
    void acceptsADomain() {
        assertThat(new SignInProperties("school.example").allowedDomain()).isEqualTo("school.example");
    }

    @ParameterizedTest
    @NullSource
    @ValueSource(strings = {"", " ", "*", "school", "student@school.example", "https://school.example"})
    void refusesAnythingElseSoTheAppCannotStartWideOpen(String domain) {
        assertThatIllegalArgumentException().isThrownBy(() -> new SignInProperties(domain));
    }
}
