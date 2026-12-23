package lunchmenu.web;

import lunchmenu.menu.MenuUnavailableException;
import lunchmenu.menu.WeekOutOfRangeException;
import org.springframework.http.HttpStatus;
import org.springframework.http.ProblemDetail;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.RestControllerAdvice;
import org.springframework.web.method.annotation.MethodArgumentTypeMismatchException;

/** Turns errors into short messages. Technical details stay in the server's log. */
@RestControllerAdvice
public class ApiErrorHandler {

    @ExceptionHandler
    ProblemDetail menuUnavailable(MenuUnavailableException e) {
        return ProblemDetail.forStatusAndDetail(HttpStatus.SERVICE_UNAVAILABLE,
                "The menu is not available right now. Please try again in a few minutes.");
    }

    @ExceptionHandler
    ProblemDetail weekOutOfRange(WeekOutOfRangeException e) {
        return ProblemDetail.forStatusAndDetail(HttpStatus.BAD_REQUEST,
                "Menus are only shown for last week through four weeks from now.");
    }

    @ExceptionHandler
    ProblemDetail notADate(MethodArgumentTypeMismatchException e) {
        return ProblemDetail.forStatusAndDetail(HttpStatus.BAD_REQUEST,
                "The date must look like 2030-03-04.");
    }
}
