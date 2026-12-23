package lunchmenu;

import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;
import org.springframework.boot.context.properties.ConfigurationPropertiesScan;

/** Starts the web server and lets Spring find the other classes in this package. */
@SpringBootApplication
@ConfigurationPropertiesScan
public class LunchMenuApplication {

    public static void main(String[] args) {
        SpringApplication.run(LunchMenuApplication.class, args);
    }
}
