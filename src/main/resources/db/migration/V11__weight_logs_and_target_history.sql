-- Sprint A (V11): Weight Check-ins + Historical Daily Target Snapshots
-- 1. Track daily body-weight check-ins (one entry per user per date; upsertable).
-- 2. Snapshot user targets by effective_date so past Daily Summaries never get rewritten when goals change.

CREATE TABLE IF NOT EXISTS user_weight_logs (
    id BIGSERIAL PRIMARY KEY,
    user_id UUID NOT NULL,
    date DATE NOT NULL,
    weight_kg DECIMAL(5,2) NOT NULL CHECK (weight_kg >= 20 AND weight_kg <= 500),
    note VARCHAR(255),
    created_at TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP,
    updated_at TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP,

    CONSTRAINT fk_weight_logs_user
        FOREIGN KEY (user_id)
        REFERENCES users(id)
        ON DELETE CASCADE,

    CONSTRAINT uq_weight_logs_user_date
        UNIQUE (user_id, date)
);

CREATE INDEX IF NOT EXISTS idx_weight_logs_user_date
    ON user_weight_logs (user_id, date DESC);

CREATE TABLE IF NOT EXISTS user_target_history (
    id BIGSERIAL PRIMARY KEY,
    user_id UUID NOT NULL,
    effective_date DATE NOT NULL,
    target_calories DECIMAL(10,2) NOT NULL,
    target_protein_grams DECIMAL(10,2) NOT NULL,
    target_carbs_grams DECIMAL(10,2) NOT NULL,
    target_fat_grams DECIMAL(10,2) NOT NULL,
    target_fiber_grams DECIMAL(10,2) NOT NULL,
    target_water_ml DECIMAL(10,2) NOT NULL,
    bmr DECIMAL(10,2),
    tdee DECIMAL(10,2),
    created_at TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP,

    CONSTRAINT fk_target_history_user
        FOREIGN KEY (user_id)
        REFERENCES users(id)
        ON DELETE CASCADE,

    CONSTRAINT uq_target_history_user_date
        UNIQUE (user_id, effective_date)
);

CREATE INDEX IF NOT EXISTS idx_target_history_user_date
    ON user_target_history (user_id, effective_date DESC);

-- Backfill existing current targets so existing users immediately have a baseline history snapshot.
INSERT INTO user_target_history (
    user_id, effective_date,
    target_calories, target_protein_grams, target_carbs_grams, target_fat_grams,
    target_fiber_grams, target_water_ml, bmr, tdee
)
SELECT
    user_id,
    COALESCE(calculated_at::date, CURRENT_DATE),
    target_calories, target_protein_grams, target_carbs_grams, target_fat_grams,
    target_fiber_grams, target_water_ml, bmr, tdee
FROM user_targets
ON CONFLICT (user_id, effective_date) DO NOTHING;
