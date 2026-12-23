package lunchmenu;

import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;

/** Starts the web server and lets Spring find the other classes in this package. */
@SpringBootApplication
public class LunchMenuApplication {

    public static void main(String[] args) {
        SpringApplication.run(LunchMenuApplication.class, args);
    }
}
