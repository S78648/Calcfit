-- V10: Fixes sprint (v2)
-- 1. Support Quick Add (manual calories/macros) in daily_food_logs without requiring a catalog food_item_id.
-- 2. Add daily_water_logs table so the displayed hydration goal is actually trackable.

ALTER TABLE daily_food_logs
    ADD COLUMN IF NOT EXISTS is_quick_add BOOLEAN NOT NULL DEFAULT FALSE,
    ADD COLUMN IF NOT EXISTS custom_name VARCHAR(255);

ALTER TABLE daily_food_logs
    ALTER COLUMN nutrition_profile_id DROP NOT NULL;

ALTER TABLE daily_food_logs
    DROP CONSTRAINT IF EXISTS chk_log_one_source;

ALTER TABLE daily_food_logs
    ADD CONSTRAINT chk_log_one_source CHECK (
        (is_quick_add = FALSE AND nutrition_profile_id IS NOT NULL AND (
            (food_item_id IS NOT NULL AND recipe_id IS NULL)
            OR (food_item_id IS NULL AND recipe_id IS NOT NULL)
        ))
        OR (is_quick_add = TRUE AND food_item_id IS NULL AND recipe_id IS NULL AND custom_name IS NOT NULL)
    );

CREATE TABLE IF NOT EXISTS daily_water_logs (
    id BIGSERIAL PRIMARY KEY,
    user_id UUID NOT NULL,
    date DATE NOT NULL,
    amount_ml INT NOT NULL CHECK (amount_ml > 0 AND amount_ml <= 5000),
    created_at TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP,

    CONSTRAINT fk_daily_water_logs_user
        FOREIGN KEY (user_id)
        REFERENCES users(id)
        ON DELETE CASCADE
);

CREATE INDEX IF NOT EXISTS idx_daily_water_logs_user_date
    ON daily_water_logs (user_id, date DESC);
