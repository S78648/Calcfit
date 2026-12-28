-- Sprint E (Fast Daily Logging):
-- Allow users to save reusable private custom food items inside the existing food_items catalog.
-- Global seeded foods keep created_by_user_id = NULL; user-created foods are visible only to their owner.

ALTER TABLE food_items
    ADD COLUMN IF NOT EXISTS created_by_user_id UUID NULL
        REFERENCES users(id) ON DELETE CASCADE;

CREATE INDEX IF NOT EXISTS idx_food_items_user_active_lower_name
    ON food_items (created_by_user_id, LOWER(name))
    WHERE deleted_at IS NULL AND created_by_user_id IS NOT NULL;
