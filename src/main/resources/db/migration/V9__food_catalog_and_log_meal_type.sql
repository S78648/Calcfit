-- Step 2 (v1 Food Catalog + Daily Food Logging):
-- 1. Add meal_type to daily_food_logs so logs group cleanly into BREAKFAST/LUNCH/DINNER/SNACK.
--    (Matches existing meal_type_enum and MealTypeEnum.java.)
-- 2. Add soft-delete-aware case-insensitive index on food_items.name.
-- 3. Seed 18 everyday Indian food items (idempotent via fixed UUIDs + ON CONFLICT DO NOTHING).
--    Nutrition values represent 1 serving (reference_quantity + reference_unit).

ALTER TABLE daily_food_logs
    ADD COLUMN IF NOT EXISTS meal_type meal_type_enum NOT NULL DEFAULT 'SNACK';

-- Drop the migration-only default so future inserts that forget meal_type fail loudly.
ALTER TABLE daily_food_logs
    ALTER COLUMN meal_type DROP DEFAULT;

CREATE INDEX IF NOT EXISTS idx_daily_food_logs_user_date_meal
    ON daily_food_logs (user_id, date DESC, meal_type);

CREATE INDEX IF NOT EXISTS idx_food_items_active_lower_name
    ON food_items (LOWER(name))
    WHERE deleted_at IS NULL;

-- Ensure at least one serving size is clearly represented per seeded item.
-- Macro totals: calories_kcal, protein_g, carbs_g, fat_g, fiber_g (all per 1 reference serving).
INSERT INTO nutrition_profiles (id, reference_quantity, reference_unit) VALUES
    ('11111111-0000-4000-8000-000000000001', 100.00, 'g'),       -- Cooked Basmati Rice
    ('11111111-0000-4000-8000-000000000002',   1.00, 'piece'),   -- Whole Wheat Roti (Chapati)
    ('11111111-0000-4000-8000-000000000003', 200.00, 'g'),       -- Yellow Dal Tadka
    ('11111111-0000-4000-8000-000000000004', 200.00, 'g'),       -- Moong Dal Khichdi
    ('11111111-0000-4000-8000-000000000005', 100.00, 'g'),       -- Paneer (Low-fat)
    ('11111111-0000-4000-8000-000000000006', 150.00, 'g'),       -- Paneer Bhurji
    ('11111111-0000-4000-8000-000000000007', 100.00, 'g'),       -- Grilled Chicken Breast
    ('11111111-0000-4000-8000-000000000008',   1.00, 'piece'),   -- Boiled Egg
    ('11111111-0000-4000-8000-000000000009', 150.00, 'g'),       -- Plain Curd (Dahi)
    ('11111111-0000-4000-8000-000000000010', 100.00, 'g'),       -- Greek Yogurt (Plain)
    ('11111111-0000-4000-8000-000000000011', 250.00, 'g'),       -- Oatmeal with Milk
    ('11111111-0000-4000-8000-000000000012',   1.00, 'serving'), -- Poha (with Peanuts)
    ('11111111-0000-4000-8000-000000000013',   2.00, 'piece'),   -- Idli (Steamed)
    ('11111111-0000-4000-8000-000000000014',   1.00, 'serving'), -- Moong Dal Cheela
    ('11111111-0000-4000-8000-000000000015',  28.00, 'g'),       -- Roasted Almonds
    ('11111111-0000-4000-8000-000000000016',   1.00, 'piece'),   -- Banana (Medium)
    ('11111111-0000-4000-8000-000000000017', 250.00, 'ml'),      -- Masala Chaas (Buttermilk)
    ('11111111-0000-4000-8000-000000000018', 250.00, 'ml')       -- Green Tea (Unsweetened)
ON CONFLICT (id) DO NOTHING;

INSERT INTO nutrition_macros (nutrition_profile_id, calories_kcal, protein_g, carbs_g, fat_g, fiber_g) VALUES
    ('11111111-0000-4000-8000-000000000001', 130.00,  2.70, 28.20,  0.30, 0.40),
    ('11111111-0000-4000-8000-000000000002', 104.00,  3.10, 18.00,  2.10, 2.50),
    ('11111111-0000-4000-8000-000000000003', 210.00, 11.20, 26.50,  6.40, 6.20),
    ('11111111-0000-4000-8000-000000000004', 245.00, 10.50, 38.00,  5.20, 4.80),
    ('11111111-0000-4000-8000-000000000005', 220.00, 18.50,  3.20, 14.80, 0.00),
    ('11111111-0000-4000-8000-000000000006', 295.00, 19.00,  7.50, 21.00, 1.80),
    ('11111111-0000-4000-8000-000000000007', 165.00, 31.00,  0.00,  3.60, 0.00),
    ('11111111-0000-4000-8000-000000000008',  78.00,  6.30,  0.60,  5.30, 0.00),
    ('11111111-0000-4000-8000-000000000009',  92.00,  5.10,  7.00,  4.80, 0.00),
    ('11111111-0000-4000-8000-000000000010',  97.00, 10.00,  3.60,  5.00, 0.00),
    ('11111111-0000-4000-8000-000000000011', 260.00,  9.50, 40.20,  6.80, 4.50),
    ('11111111-0000-4000-8000-000000000012', 250.00,  5.80, 42.00,  6.50, 3.20),
    ('11111111-0000-4000-8000-000000000013', 116.00,  4.00, 24.00,  0.40, 1.60),
    ('11111111-0000-4000-8000-000000000014', 180.00, 11.50, 22.00,  5.10, 4.00),
    ('11111111-0000-4000-8000-000000000015', 164.00,  6.00,  6.10, 14.20, 3.50),
    ('11111111-0000-4000-8000-000000000016', 105.00,  1.30, 27.00,  0.40, 3.10),
    ('11111111-0000-4000-8000-000000000017',  65.00,  3.20,  5.50,  3.40, 0.00),
    ('11111111-0000-4000-8000-000000000018',   2.00,  0.00,  0.00,  0.00, 0.00)
ON CONFLICT (nutrition_profile_id) DO NOTHING;

INSERT INTO food_items (id, name, serving_size, nutrition_profile_id) VALUES
    ('22222222-0000-4000-8000-000000000001', 'Cooked Basmati Rice',      100.00, '11111111-0000-4000-8000-000000000001'),
    ('22222222-0000-4000-8000-000000000002', 'Whole Wheat Roti',           1.00, '11111111-0000-4000-8000-000000000002'),
    ('22222222-0000-4000-8000-000000000003', 'Yellow Dal Tadka',         200.00, '11111111-0000-4000-8000-000000000003'),
    ('22222222-0000-4000-8000-000000000004', 'Moong Dal Khichdi',        200.00, '11111111-0000-4000-8000-000000000004'),
    ('22222222-0000-4000-8000-000000000005', 'Paneer (Low-Fat)',         100.00, '11111111-0000-4000-8000-000000000005'),
    ('22222222-0000-4000-8000-000000000006', 'Paneer Bhurji',            150.00, '11111111-0000-4000-8000-000000000006'),
    ('22222222-0000-4000-8000-000000000007', 'Grilled Chicken Breast',   100.00, '11111111-0000-4000-8000-000000000007'),
    ('22222222-0000-4000-8000-000000000008', 'Boiled Egg',                 1.00, '11111111-0000-4000-8000-000000000008'),
    ('22222222-0000-4000-8000-000000000009', 'Plain Curd (Dahi)',        150.00, '11111111-0000-4000-8000-000000000009'),
    ('22222222-0000-4000-8000-000000000010', 'Greek Yogurt (Plain)',     100.00, '11111111-0000-4000-8000-000000000010'),
    ('22222222-0000-4000-8000-000000000011', 'Oatmeal with Milk',        250.00, '11111111-0000-4000-8000-000000000011'),
    ('22222222-0000-4000-8000-000000000012', 'Poha with Peanuts',          1.00, '11111111-0000-4000-8000-000000000012'),
    ('22222222-0000-4000-8000-000000000013', 'Steamed Idli',               2.00, '11111111-0000-4000-8000-000000000013'),
    ('22222222-0000-4000-8000-000000000014', 'Moong Dal Cheela',           1.00, '11111111-0000-4000-8000-000000000014'),
    ('22222222-0000-4000-8000-000000000015', 'Roasted Almonds',           28.00, '11111111-0000-4000-8000-000000000015'),
    ('22222222-0000-4000-8000-000000000016', 'Banana (Medium)',            1.00, '11111111-0000-4000-8000-000000000016'),
    ('22222222-0000-4000-8000-000000000017', 'Masala Chaas (Buttermilk)',250.00, '11111111-0000-4000-8000-000000000017'),
    ('22222222-0000-4000-8000-000000000018', 'Green Tea (Unsweetened)',  250.00, '11111111-0000-4000-8000-000000000018')
ON CONFLICT (id) DO NOTHING;
