// Search and allergen filtering. These functions never touch the page, so they are easy to test.

/**
 * Keeps the foods that match the search and do not carry a hidden allergen label.
 * Stations with nothing left are dropped.
 */
export function filterStations(stations, searchText, hiddenAllergens) {
  const words = searchText.toLowerCase().split(/\s+/).filter(Boolean);
  return stations
    .map((station) => ({
      name: station.name,
      foods: station.foods.filter((food) =>
        matchesSearch(food, station.name, words) && !hasHiddenLabel(food, hiddenAllergens)),
    }))
    .filter((station) => station.foods.length > 0);
}

export function countFoods(stations) {
  return stations.reduce((total, station) => total + station.foods.length, 0);
}

function matchesSearch(food, stationName, words) {
  const text = `${food.name} ${food.description} ${stationName}`.toLowerCase();
  return words.every((word) => text.includes(word));
}

function hasHiddenLabel(food, hiddenAllergens) {
  return food.allergens.some((allergen) => hiddenAllergens.has(allergen));
}
