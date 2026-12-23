# McMahon Lunch Menu

[![Tests](https://github.com/davids-gif-crypto/school-lunch-menu/actions/workflows/tests.yml/badge.svg?branch=main)](https://github.com/davids-gif-crypto/school-lunch-menu/actions/workflows/tests.yml)

A web app that will show the school lunch menu to students at Brien McMahon High
School in Norwalk, CT.

**Status:** early development. The app starts and answers a status check. Menus,
sign-in and the web page are not built yet.

## Run it

You need Java 21 or newer. The included `mvnw` script downloads Maven for you.

```bash
./mvnw spring-boot:run
```

Then open <http://localhost:8080/api/status>. Press Ctrl+C to stop the app.

On Windows, use `mvnw.cmd` instead of `./mvnw`.

## Test it

```bash
./mvnw verify
```

GitHub Actions runs the same command on every push.

This project is built with AI assistance.
