package lunchmenu.web;

import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RestController;

/** Answers "is the app running?" so people and hosting tools can check it quickly. */
@RestController
public class StatusController {

    /** The reply. Spring turns this record into JSON: {"status": "ok"}. */
    public record Status(String status) {
    }

    @GetMapping("/api/status")
    public Status status() {
        return new Status("ok");
    }
}
