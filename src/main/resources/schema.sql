-- One row per week. menu_json holds our cleaned-up menu, not the source's original answer.
CREATE TABLE IF NOT EXISTS saved_week (
    starts_on TEXT PRIMARY KEY,
    menu_json TEXT NOT NULL,
    saved_at  TEXT NOT NULL
);
