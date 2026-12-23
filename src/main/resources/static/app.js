// Draws the menu page. Menu text always goes in as plain text, never as HTML, so a food name that
// contains code cannot run on the page.
import { countFoods, filterStations } from './menu-filter.js';

const RELOAD_AFTER_MS = 15 * 60 * 1000;

const page = {
  demoNote: document.getElementById('demo-note'),
  outdatedNote: document.getElementById('outdated-note'),
  signOut: document.getElementById('sign-out'),
  showToday: document.getElementById('show-today'),
  showWeek: document.getElementById('show-week'),
  filters: document.getElementById('filters'),
  search: document.getElementById('search'),
  allergenChoices: document.getElementById('allergen-choices'),
  hiddenCount: document.getElementById('hidden-count'),
  weekSwitch: document.getElementById('week-switch'),
  previousWeek: document.getElementById('previous-week'),
  nextWeek: document.getElementById('next-week'),
  title: document.getElementById('menu-title'),
  resultCount: document.getElementById('result-count'),
  menu: document.getElementById('menu'),
  updated: document.getElementById('updated'),
};

const state = {
  view: 'today',
  thisWeek: null, // the week that contains today
  shownWeek: null, // the week picked in the week view
  hiddenAllergens: new Set(),
  loadedAt: 0,
};

// ---------- Getting menus ----------

/** Asks our server for a week. Leaving out the date means this week. */
async function fetchMenu(date) {
  let response;
  try {
    response = await fetch(date ? `/api/menu?date=${encodeURIComponent(date)}` : '/api/menu');
  } catch {
    throw new Error('We could not reach the menu. Check your internet connection and try again.');
  }
  if (response.status === 401) {
    location.assign('/login.html');
    return new Promise(() => {}); // the page is about to change, so never finish
  }
  if (!response.ok) {
    const problem = await response.json().catch(() => ({}));
    throw new Error(problem.detail ?? 'Something went wrong. Please try again in a few minutes.');
  }
  return response.json();
}

async function loadThisWeek() {
  try {
    state.thisWeek = await fetchMenu();
    state.shownWeek = state.thisWeek;
    state.loadedAt = Date.now();
    drawAllergenChoices();
    draw();
  } catch (error) {
    drawError(error, loadThisWeek);
  }
}

async function loadWeek(date) {
  try {
    state.shownWeek = await fetchMenu(date);
    draw();
    page.title.focus(); // tells screen readers which week is showing now
  } catch (error) {
    drawError(error, () => loadWeek(date));
  }
}

// ---------- Drawing the page ----------

function draw() {
  const showingToday = state.view === 'today';
  const week = showingToday ? state.thisWeek : state.shownWeek;

  page.showToday.setAttribute('aria-pressed', String(showingToday));
  page.showWeek.setAttribute('aria-pressed', String(!showingToday));
  page.weekSwitch.hidden = showingToday;
  page.previousWeek.disabled = !week.previousWeek;
  page.nextWeek.disabled = !week.nextWeek;
  page.demoNote.hidden = !week.demo;
  page.signOut.hidden = week.demo;
  page.outdatedNote.hidden = !week.outdated;
  page.outdatedNote.textContent = week.outdated
    ? `We cannot get the newest menu right now. This is the last one we saved, from ${formatTime(week.updatedAt)}.`
    : '';
  page.updated.textContent = `Menu updated ${formatTime(week.updatedAt)}.`;

  if (showingToday) {
    drawToday(week);
  } else {
    drawWeek(week);
  }
}

function drawToday(week) {
  const today = week.days.find((day) => day.date === week.today);
  page.title.textContent = formatDay(today.date);
  if (today.status !== 'MENU') {
    page.resultCount.textContent = '';
    page.menu.replaceChildren(create('p', { className: 'empty-day' }, dayMessage(today)));
    return;
  }
  const stations = applyFilters(today.stations);
  drawResultCount(countFoods(stations), countFoods(today.stations));
  page.menu.replaceChildren(drawStations(stations, 'h3'));
}

function drawWeek(week) {
  const isWeekend = (day) => day.status === 'WEEKEND';
  const days = week.days.filter((day) => !isWeekend(day));
  page.title.textContent = `Week of ${formatDay(days[0].date, { weekday: undefined })}`;

  let shown = 0;
  let total = 0;
  const drawnDays = days.map((day) => {
    const stations = applyFilters(day.stations);
    shown += countFoods(stations);
    total += countFoods(day.stations);
    return drawDay(day, stations, day.date === week.today);
  });
  drawResultCount(shown, total);
  page.menu.replaceChildren(...drawnDays);
}

function drawDay(day, stations, isToday) {
  const heading = create('h3', {}, formatDay(day.date) + (isToday ? ' (today)' : ''));
  if (day.status !== 'MENU') {
    return create('section', { className: 'day' }, heading,
      create('p', { className: 'empty-day' }, dayMessage(day)));
  }
  const count = countFoods(stations);
  const details = create('details', { className: 'day' },
    create('summary', {}, heading, ' ', create('span', { className: 'hint' }, foodCount(count))),
    drawStations(stations, 'h4'));
  details.open = isToday || (isFiltering() && count > 0);
  return details;
}

function drawStations(stations, headingTag) {
  if (stations.length === 0) {
    return create('p', { className: 'empty-day' }, 'No foods match your search and filters.');
  }
  return create('div', { className: 'stations' }, ...stations.map((station) =>
    create('section', { className: 'station' },
      create(headingTag, {}, station.name),
      create('ul', {}, ...station.foods.map(drawFood)))));
}

function drawFood(food) {
  const labels = [...food.allergens, ...food.otherLabels];
  const parts = [create('p', { className: 'food-name' }, food.name)];
  if (food.description) {
    parts.push(create('p', { className: 'food-description' }, food.description));
  }
  parts.push(create('p', { className: labels.length ? 'labels' : 'labels no-labels' },
    labels.length ? `Labels: ${labels.join(', ')}` : 'No allergen labels listed'));
  if (food.calories !== null) {
    parts.push(create('p', { className: 'calories' }, `${food.calories} calories`));
  }
  return create('li', { className: 'food' }, ...parts);
}

function drawAllergenChoices() {
  if (page.allergenChoices.childElementCount > 0) {
    return; // keep the student's choices when the menu reloads
  }
  page.allergenChoices.append(...state.thisWeek.allergens.map((allergen) => {
    const checkbox = create('input', { type: 'checkbox', value: allergen });
    checkbox.addEventListener('change', () => {
      if (checkbox.checked) {
        state.hiddenAllergens.add(allergen);
      } else {
        state.hiddenAllergens.delete(allergen);
      }
      const count = state.hiddenAllergens.size;
      page.hiddenCount.textContent = count ? ` (${count} chosen)` : '';
      draw();
    });
    return create('label', { className: 'choice' }, checkbox, ` ${allergen}`);
  }));
}

function drawResultCount(shown, total) {
  page.resultCount.textContent = isFiltering() ? `Showing ${shown} of ${foodCount(total)}.` : '';
}

function drawError(error, tryAgain) {
  const button = create('button', { type: 'button', className: 'main-button' }, 'Try again');
  button.addEventListener('click', tryAgain);
  page.title.textContent = 'Menu unavailable';
  page.resultCount.textContent = error.message;
  page.updated.textContent = '';
  page.menu.replaceChildren(button);
}

// ---------- Small helpers ----------

function applyFilters(stations) {
  return filterStations(stations, page.search.value, state.hiddenAllergens);
}

function isFiltering() {
  return page.search.value.trim() !== '' || state.hiddenAllergens.size > 0;
}

function dayMessage(day) {
  switch (day.status) {
    case 'WEEKEND':
      return 'It is the weekend, so there is no school lunch today.';
    case 'CLOSED':
      return `No school lunch. The menu lists this day as closed${day.note ? `: ${day.note}` : ''}.`;
    default:
      return 'No menu has been posted for this day. Check back later or ask the cafeteria.';
  }
}

function foodCount(count) {
  return count === 1 ? '1 food' : `${count} foods`;
}

/** Noon keeps the date from slipping to the day before in some time zones. */
function formatDay(date, options = {}) {
  return new Date(`${date}T12:00:00`).toLocaleDateString('en-US',
    { weekday: 'long', month: 'long', day: 'numeric', ...options });
}

function formatTime(instant) {
  return new Date(instant).toLocaleString('en-US',
    { weekday: 'short', month: 'short', day: 'numeric', hour: 'numeric', minute: '2-digit' });
}

/** Builds an element. Text children become plain text, never HTML. */
function create(tag, properties, ...children) {
  const element = Object.assign(document.createElement(tag), properties);
  element.append(...children);
  return element;
}

async function signOut() {
  const token = document.cookie.match(/(?:^|; )XSRF-TOKEN=([^;]+)/)?.[1] ?? '';
  const response = await fetch('/logout', {
    method: 'POST',
    headers: { 'X-XSRF-TOKEN': decodeURIComponent(token) },
  }).catch(() => null);
  if (response?.ok) {
    location.assign('/login.html?signed-out');
  } else {
    page.resultCount.textContent = 'Sign out did not work. Close your browser to be safe.';
  }
}

// ---------- Reacting to the student ----------

function switchView(view) {
  if (!state.thisWeek) {
    return; // nothing loaded yet
  }
  state.view = view;
  draw();
}

page.showToday.addEventListener('click', () => switchView('today'));
page.showWeek.addEventListener('click', () => switchView('week'));
page.previousWeek.addEventListener('click', () => loadWeek(state.shownWeek.previousWeek));
page.nextWeek.addEventListener('click', () => loadWeek(state.shownWeek.nextWeek));
page.search.addEventListener('input', () => state.thisWeek && draw());
page.filters.addEventListener('submit', (event) => event.preventDefault());
page.signOut.addEventListener('click', signOut);

// A Chromebook may wake up on a new day with this page still open.
document.addEventListener('visibilitychange', () => {
  if (!document.hidden && Date.now() - state.loadedAt > RELOAD_AFTER_MS) {
    loadThisWeek();
  }
});

loadThisWeek();
