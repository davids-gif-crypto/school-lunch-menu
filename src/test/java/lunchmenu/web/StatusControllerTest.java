package lunchmenu.web;

import static org.assertj.core.api.Assertions.assertThat;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.boot.webmvc.test.autoconfigure.WebMvcTest;
import org.springframework.test.web.servlet.assertj.MockMvcTester;

/** Loads only the web layer and sends it pretend requests, so no real server is needed. */
@WebMvcTest(StatusController.class)
@AutoConfigureMockMvc(addFilters = false) // sign-in has its own tests
class StatusControllerTest {

    @Autowired
    private MockMvcTester mvc;

    @Test
    void statusReportsOkAsJson() {
        assertThat(mvc.get().uri("/api/status"))
                .hasStatusOk()
                .bodyJson()
                .isStrictlyEqualTo("""
                        {"status": "ok"}
                        """);
    }

    @Test
    void unknownPageIsNotFound() {
        assertThat(mvc.get().uri("/api/not-a-page")).hasStatus(404);
    }
}
