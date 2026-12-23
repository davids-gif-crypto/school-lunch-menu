# McMahon Lunch Menu

[![Tests](https://github.com/davids-gif-crypto/school-lunch-menu/actions/workflows/tests.yml/badge.svg?branch=main)](https://github.com/davids-gif-crypto/school-lunch-menu/actions/workflows/tests.yml)

A web app that shows today's school lunch to students at Brien McMahon High School in
Norwalk, CT. It is built with Java 21, Spring Boot, SQLite and plain HTML, CSS and JavaScript.

![Today's lunch on a laptop, showing made-up foods grouped by station](docs/images/today.png)

**Status:** the app works in demo mode with made-up menus. It is not deployed. Sign-in passes
tests against a fake Google server, but it has not been used with real school accounts. That needs
approval from the school district's IT department first.

## The problem

The district's menu site covers every school and meal, so finding today's lunch takes several
steps. A high school lunch also has more than 50 foods across several stations. This app opens
straight to today's lunch and lets students search it or hide foods by allergen label.

## Features

- Today's lunch first, plus a week view
- Search by food, description or station
- Hide foods by allergen label, with a reminder to check with cafeteria staff
- Clear messages for weekends, closed days and menus that are not posted yet
- If the menu source is down, shows the last saved menu and when it was saved
- Works on phones and Chromebooks, by keyboard and with dark mode
- Demo mode that needs no account

<p>
  <img src="docs/images/phone.png" width="250" alt="Today's lunch on a phone">
  <img src="docs/images/week-filtered.png" width="560" alt="Week view with foods labeled milk or egg hidden and a closed day">
</p>

## Try the demo

You need Java 21 or newer. The included `mvnw` script downloads Maven for you.

```bash
./mvnw spring-boot:run -Dspring-boot.run.profiles=demo
```

Open <http://localhost:8080>. Press Ctrl+C to stop. On Windows, use `mvnw.cmd`.

Or use Docker:

```bash
docker build -t lunch-menu .
docker run --rm -p 127.0.0.1:8080:8080 -e SPRING_PROFILES_ACTIVE=demo lunch-menu
```

All foods in demo mode are made up. It never contacts the real menu source.

## How it works

```mermaid
flowchart LR
    student["Student's browser"] --> security
    subgraph app["Spring Boot app"]
        security["Security<br/>school sign-in, request limits"] --> web["Web layer<br/>MenuController"]
        web --> service["Business logic<br/>MenuService"]
        service --> store["Storage<br/>SqliteMenuStore"]
        service --> source{"MenuSource"}
        source -->|real app| client["API client<br/>NutrisliceClient"]
        source -->|demo mode| demo["DemoMenuSource"]
    end
    store --> db[("SQLite file")]
    client --> nutrislice["Nutrislice API"]
```

1. The browser asks the app for a week of menus.
2. `MenuService` looks for a saved copy. If it is less than two hours old, it is sent right away.
3. Otherwise the app downloads that week, checks it, saves it and sends it.
4. If the download fails, the app sends the last saved copy, marked as outdated. It then leaves
   Nutrislice alone for five minutes.

| Folder | Job |
|---|---|
| `nutrislice` | Talks to the menu API: timeouts, retries and data checks |
| `menu` | The rules: which week, how fresh, and what to do in an outage |
| `storage` | Saves menus in SQLite |
| `web` | Turns menus into JSON and errors into short messages |
| `security` | Sign-in, request limits and browser protections |
| `demo` | Made-up menus |

## Testing

```bash
./mvnw verify
node --test src/test/js/menu-filter.test.js
```

GitHub Actions runs both on every push, then builds the Docker image and checks that it serves the
demo. Tests use made-up menus and never contact Nutrislice or Google. They cover:

- normal menus, missing fields, bad data, oversized answers, slow servers and outages
- 200 students opening the app at once, which must cause only one download
- a complete sign-in against a fake Google that signs real tokens. Personal accounts, other
  schools, forged tokens and expired tokens must all be refused.

## Security and privacy

- **School accounts only.** The server checks the school domain in Google's signed token. Hiding a
  button in the browser would not be enough, because anyone can edit a page.
- **Almost no student data.** After that check, the app forgets who signed in. It does not save
  names, emails or Google IDs. Search and allergy choices never leave the student's device.
- **Safe by default.** Without a school domain setting, the real app refuses to start. It also only
  accepts connections from its own computer unless told otherwise.
- **Outside data is not trusted.** Menus are checked for shape, size and dates, and shown as plain
  text so they cannot run code on the page.
- **Fair use.** Menus are reused for two hours, and each student has a request limit.
- **Secrets stay out of the code.** They come from environment variables. See `.env.example`.

**One limit to know about:** a Google domain usually covers a whole school district, and the token
does not say which school a student attends. Limiting the app to one school also needs the
district's IT department to allow it for that school's group only.

### Allergen labels

A missing label does not mean a food is safe. The app says "No allergen labels listed" and never
calls a food allergen-free. The source has no dietary labels, such as vegetarian, so there is no
dietary filter.

## Running the real app

The menus belong to the school and its providers, so please get their permission first.

1. In Google Cloud, create an OAuth client for a web application. Add this redirect address:
   `http://localhost:8080/login/oauth2/code/google`
2. Copy `.env.example` to `.env` and fill it in. Git ignores `.env`.
3. Start the app:

```bash
set -a; source .env; set +a
./mvnw spring-boot:run
```

Before putting it online, it needs approval from the district's IT department, an HTTPS address, and
a test with real school accounts. Behind an HTTPS proxy, also set
`SERVER_FORWARD_HEADERS_STRATEGY=native`.

## Lessons from this project

- Reading an API's real answers beats guessing. The address, the empty weekends and the blank
  holiday names all came from checking.
- Missing information needs its own message. "No label" and "no allergens" are very different.
- Outages are normal. Saving the last good answer turns an error page into a small notice.
- The easiest data to protect is data you never keep.

## Future improvements

- Test with real school accounts after IT approval
- Ask Nutrislice "has this changed?" before downloading a whole week again
- Notify students when a favorite food is on the menu, without storing who they are
- Add automated accessibility and browser tests

## AI assistance

I built this project with AI assistance. Claude Code wrote most of the code, tests and
documentation from my requirements, and I directed the work and made the project decisions.
