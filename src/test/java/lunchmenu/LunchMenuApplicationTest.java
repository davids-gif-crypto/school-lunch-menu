package lunchmenu;

import static org.assertj.core.api.Assertions.assertThat;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.web.servlet.assertj.MockMvcTester;

/** Starts the whole app in demo mode, with every real part connected. */
@SpringBootTest
@AutoConfigureMockMvc
@ActiveProfiles("demo")
class LunchMenuApplicationTest {

    @Autowired
    private MockMvcTester mvc;

    @Test
    void demoModeShowsMadeUpMenusWithoutSignIn() {
        assertThat(mvc.get().uri("/api/menu")).hasStatusOk().bodyJson()
                .hasPathSatisfying("$.demo", demo -> assertThat(demo).isEqualTo(true))
                .hasPathSatisfying("$.days.length()", days -> assertThat(days).isEqualTo(7));
    }
}
