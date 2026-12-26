-- Sprint B (V12): Live Recipe Persistence from Catalog Food Items
-- Links user recipes directly to food_items (with serving multiplier) so saved recipes
-- compute real per-serving macros server-side and can be logged to daily_food_logs in 1 click.

CREATE TABLE IF NOT EXISTS recipe_food_items (
    id BIGSERIAL PRIMARY KEY,
    recipe_id UUID NOT NULL,
    food_item_id UUID NOT NULL,
    servings DECIMAL(8,2) NOT NULL CHECK (servings > 0 AND servings <= 100),

    CONSTRAINT fk_recipe_food_items_recipe
        FOREIGN KEY (recipe_id)
        REFERENCES recipes(id)
        ON DELETE CASCADE,

    CONSTRAINT fk_recipe_food_items_food
        FOREIGN KEY (food_item_id)
        REFERENCES food_items(id)
        ON DELETE RESTRICT
);

CREATE INDEX IF NOT EXISTS idx_recipe_food_items_recipe
    ON recipe_food_items (recipe_id);

ALTER TABLE recipes
    ADD COLUMN IF NOT EXISTS dietary_tags VARCHAR(500);
