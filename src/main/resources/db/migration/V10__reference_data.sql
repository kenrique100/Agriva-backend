-- V10  Reference data: system feed templates, nutrient requirements,
--      default water thresholds

-- System formulation templates
INSERT INTO formulation_template
(id, farm_id, name, target_species, description, created_at, updated_at)
VALUES
    ('00000000-0000-0000-0000-000000000100',
     NULL,
     'AGRIVA_DEFAULT_TILAPIA_GROWER',
     'TILAPIA',
     'Agriva canonical tilapia grower recipe. 15 lines, sums to 100%. Use as a starting point; clone to a farm template to customise.',
     NOW(), NOW());

INSERT INTO formulation_template_line
(id, template_id, ingredient_name, percentage)
VALUES
    ('00000000-0000-0000-0001-000000000001', '00000000-0000-0000-0000-000000000100', 'Soya beans',          30.0000),
    ('00000000-0000-0000-0001-000000000002', '00000000-0000-0000-0000-000000000100', 'Groundnuts',          10.0000),
    ('00000000-0000-0000-0001-000000000003', '00000000-0000-0000-0000-000000000100', 'Blood Meal',           5.0000),
    ('00000000-0000-0000-0001-000000000004', '00000000-0000-0000-0000-000000000100', 'Fish Meal',           10.0000),
    ('00000000-0000-0000-0001-000000000005', '00000000-0000-0000-0000-000000000100', 'Maize',               20.0000),
    ('00000000-0000-0000-0001-000000000006', '00000000-0000-0000-0000-000000000100', 'Cassava',             10.0000),
    ('00000000-0000-0000-0001-000000000007', '00000000-0000-0000-0000-000000000100', 'Diphosphate Calcium',  2.0000),
    ('00000000-0000-0000-0001-000000000008', '00000000-0000-0000-0000-000000000100', 'Bone Meal',            2.0000),
    ('00000000-0000-0000-0001-000000000009', '00000000-0000-0000-0000-000000000100', 'Marine Shell Flour',   2.0000),
    ('00000000-0000-0000-0001-000000000010', '00000000-0000-0000-0000-000000000100', 'Salt',                 0.5000),
    ('00000000-0000-0000-0001-000000000011', '00000000-0000-0000-0000-000000000100', 'Vitamin C',            0.5000),
    ('00000000-0000-0000-0001-000000000012', '00000000-0000-0000-0000-000000000100', 'Premix',               1.0000),
    ('00000000-0000-0000-0001-000000000013', '00000000-0000-0000-0000-000000000100', 'Palm Oil',             2.0000),
    ('00000000-0000-0000-0001-000000000014', '00000000-0000-0000-0000-000000000100', 'Anti-toxin',           0.0500),
    ('00000000-0000-0000-0001-000000000015', '00000000-0000-0000-0000-000000000100', 'Wheat Bran',           4.9500);

INSERT INTO formulation_template
(id, farm_id, name, target_species, description, created_at, updated_at)
VALUES
    ('00000000-0000-0000-0000-000000000101',
     NULL,
     'AGRIVA_DEFAULT_CATFISH_GROWER',
     'CATFISH',
     'Agriva canonical catfish grower recipe. 15 lines, sums to 100%. '
         'Starting recipe, not nutritional advice — confirm with a feed '
         'nutritionist before production use. Clone to a farm template to customise.',
     NOW(), NOW());

INSERT INTO formulation_template_line
(id, template_id, ingredient_name, percentage)
VALUES
    ('00000000-0000-0000-0002-000000000001', '00000000-0000-0000-0000-000000000101', 'Soya beans',          35.0000),
    ('00000000-0000-0000-0002-000000000002', '00000000-0000-0000-0000-000000000101', 'Fish Meal',           20.0000),
    ('00000000-0000-0000-0002-000000000003', '00000000-0000-0000-0000-000000000101', 'Groundnuts',          10.0000),
    ('00000000-0000-0000-0002-000000000004', '00000000-0000-0000-0000-000000000101', 'Maize',                9.5000),
    ('00000000-0000-0000-0002-000000000005', '00000000-0000-0000-0000-000000000101', 'Blood Meal',           6.0000),
    ('00000000-0000-0000-0002-000000000006', '00000000-0000-0000-0000-000000000101', 'Cassava',              4.0000),
    ('00000000-0000-0000-0002-000000000007', '00000000-0000-0000-0000-000000000101', 'Diphosphate Calcium',  2.0000),
    ('00000000-0000-0000-0002-000000000008', '00000000-0000-0000-0000-000000000101', 'Bone Meal',            2.0000),
    ('00000000-0000-0000-0002-000000000009', '00000000-0000-0000-0000-000000000101', 'Marine Shell Flour',   1.5000),
    ('00000000-0000-0000-0002-000000000010', '00000000-0000-0000-0000-000000000101', 'Salt',                 0.5000),
    ('00000000-0000-0000-0002-000000000011', '00000000-0000-0000-0000-000000000101', 'Vitamin C',            0.5000),
    ('00000000-0000-0000-0002-000000000012', '00000000-0000-0000-0000-000000000101', 'Premix',               1.0000),
    ('00000000-0000-0000-0002-000000000013', '00000000-0000-0000-0000-000000000101', 'Palm Oil',             3.0000),
    ('00000000-0000-0000-0002-000000000014', '00000000-0000-0000-0000-000000000101', 'Anti-toxin',           0.0500),
    ('00000000-0000-0000-0002-000000000015', '00000000-0000-0000-0000-000000000101', 'Wheat Bran',           4.9500);

-- Default species requirement profiles
-- Default POULTRY starter profile (crude protein 22%)
INSERT INTO species_requirement_profile
(id, consumer_type, species_code, production_type, growth_stage,
 nutrient_code, minimum_value, target_value, maximum_value, unit,
 effective_from, source_reference, verification_status)
VALUES
    (gen_random_uuid(), 'POULTRY', 'CHICKEN', 'MEAT', 'STARTER',
     'CRUDE_PROTEIN', 20, 22, 24, '%', DATE '2025-01-01', 'Agriva default', 'ESTIMATED');

-- Default POULTRY grower profile (crude protein 19%)
INSERT INTO species_requirement_profile
(id, consumer_type, species_code, production_type, growth_stage,
 nutrient_code, minimum_value, target_value, maximum_value, unit,
 effective_from, source_reference, verification_status)
VALUES
    (gen_random_uuid(), 'POULTRY', 'CHICKEN', 'MEAT', 'GROWER',
     'CRUDE_PROTEIN', 17, 19, 21, '%', DATE '2025-01-01', 'Agriva default', 'ESTIMATED');

-- Default POULTRY layer profile (crude protein 16%)
INSERT INTO species_requirement_profile
(id, consumer_type, species_code, production_type, growth_stage,
 nutrient_code, minimum_value, target_value, maximum_value, unit,
 effective_from, source_reference, verification_status)
VALUES
    (gen_random_uuid(), 'POULTRY', 'CHICKEN', 'EGG', 'LAYER',
     'CRUDE_PROTEIN', 15, 16, 18, '%', DATE '2025-01-01', 'Agriva default', 'ESTIMATED');

-- Default FISHERY tilapia grower profile (crude protein 28%)
INSERT INTO species_requirement_profile
(id, consumer_type, species_code, production_type, growth_stage,
 nutrient_code, minimum_value, target_value, maximum_value, unit,
 effective_from, source_reference, verification_status)
VALUES
    (gen_random_uuid(), 'FISHERY', 'TILAPIA', NULL, 'GROWER',
     'CRUDE_PROTEIN', 26, 28, 32, '%', DATE '2025-01-01', 'Agriva default', 'ESTIMATED');

-- Default FISHERY catfish grower profile (crude protein 32%)
INSERT INTO species_requirement_profile
(id, consumer_type, species_code, production_type, growth_stage,
 nutrient_code, minimum_value, target_value, maximum_value, unit,
 effective_from, source_reference, verification_status)
VALUES
    (gen_random_uuid(), 'FISHERY', 'CATFISH', NULL, 'GROWER',
     'CRUDE_PROTEIN', 28, 32, 36, '%', DATE '2025-01-01', 'Agriva default', 'ESTIMATED');

-- Default tilapia water thresholds (advisory)
INSERT INTO water_threshold (id, species, stage, parameter, optimal_min, optimal_max, warning_min, warning_max, critical_min, critical_max, unit, needs_review) VALUES
                                                                                                                                                                    (gen_random_uuid(), 'TILAPIA', 'ALL', 'TEMPERATURE',    26, 30, 22, 33, 18, 36, 'C',         FALSE),
                                                                                                                                                                    (gen_random_uuid(), 'TILAPIA', 'ALL', 'DISSOLVED_OXYGEN',  5, 8,  3,  12, 2,  20, 'mg/L',   FALSE),
                                                                                                                                                                    (gen_random_uuid(), 'TILAPIA', 'ALL', 'PH',              6.5, 8.5, 6.0, 9.0, 5.0, 10.0, 'pH',   FALSE),
                                                                                                                                                                    (gen_random_uuid(), 'TILAPIA', 'ALL', 'AMMONIA',          0, 0.05, 0.05, 0.3, 0.3, 1.0, 'mg/L', FALSE),
                                                                                                                                                                    (gen_random_uuid(), 'TILAPIA', 'ALL', 'NITRITE',          0, 0.1, 0.1, 0.5, 0.5, 2.0,  'mg/L', TRUE),
                                                                                                                                                                    (gen_random_uuid(), 'TILAPIA', 'ALL', 'NITRATE',          0, 50,  50, 100, 100, 300,   'mg/L', TRUE),
                                                                                                                                                                    (gen_random_uuid(), 'TILAPIA', 'ALL', 'ALKALINITY',      80, 200, 50, 300, 30, 500,   'mg/L', TRUE);