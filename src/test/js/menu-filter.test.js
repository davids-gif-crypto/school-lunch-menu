// Run with: node --test "src/test/js/*.test.js"
import assert from 'node:assert/strict';
import { test } from 'node:test';
import { countFoods, filterStations } from '../../main/resources/static/menu-filter.js';

const food = (name, allergens = [], description = '') => ({ name, description, allergens, otherLabels: [] });
const stations = [
  { name: 'Sample Grill', foods: [food('Rocket Burger', ['Wheat', 'Milk']), food('Comet Fries', [], 'Crispy potatoes')] },
  { name: 'Salad Bar', foods: [food('Moon Greens'), food('Launchpad Ranch', ['Milk', 'Egg'])] },
];
const names = (result) => result.flatMap((station) => station.foods.map((item) => item.name));

test('shows everything when nothing is chosen', () => {
  assert.equal(countFoods(filterStations(stations, '', new Set())), 4);
});

test('searches names, descriptions and stations, ignoring case and extra spaces', () => {
  assert.deepEqual(names(filterStations(stations, '  ROCKET ', new Set())), ['Rocket Burger']);
  assert.deepEqual(names(filterStations(stations, 'potatoes', new Set())), ['Comet Fries']);
  assert.deepEqual(names(filterStations(stations, 'salad moon', new Set())), ['Moon Greens']);
});

test('treats symbols in the search as plain text', () => {
  assert.deepEqual(filterStations(stations, '.*(', new Set()), []);
});

test('hides every food that carries any chosen label', () => {
  assert.deepEqual(names(filterStations(stations, '', new Set(['Milk']))), ['Comet Fries', 'Moon Greens']);
  assert.deepEqual(names(filterStations(stations, '', new Set(['Egg', 'Wheat']))), ['Comet Fries', 'Moon Greens']);
});

test('drops stations that have nothing left and leaves the original menu alone', () => {
  assert.deepEqual(filterStations(stations, 'burger', new Set()).map((s) => s.name), ['Sample Grill']);
  assert.equal(countFoods(stations), 4);
});
