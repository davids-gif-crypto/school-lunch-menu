package lunchmenu.web;

import java.time.LocalDate;
import java.util.List;
import lunchmenu.menu.Allergen;
import lunchmenu.menu.MenuResult;
import lunchmenu.menu.MenuService;
import org.springframework.core.env.Environment;
import org.springframework.core.env.Profiles;
import org.springframework.format.annotation.DateTimeFormat;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

/** Gives the web page a week of menus as JSON. */
@RestController
public class MenuController {

    private final MenuService menus;
    private final boolean demo;

    public MenuController(MenuService menus, Environment environment) {
        this.menus = menus;
        this.demo = environment.acceptsProfiles(Profiles.of("demo"));
    }

    /** Returns the week that contains the date, or this week when no date is given. */
    @GetMapping("/api/menu")
    public MenuReply menu(
            @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate date) {
        MenuResult result = menus.weekOf(date == null ? menus.today() : date);
        LocalDate sunday = result.week().startsOn();
        return new MenuReply(
                demo,
                result.today(),
                sunday,
                ifAllowed(sunday.minusWeeks(1)),
                ifAllowed(sunday.plusWeeks(1)),
                result.updatedAt(),
                result.outdated(),
                List.of(Allergen.values()),
                result.week().days().stream().map(MenuReply.Day::from).toList());
    }

    private LocalDate ifAllowed(LocalDate sunday) {
        return menus.canShowWeekOf(sunday) ? sunday : null;
    }
}
