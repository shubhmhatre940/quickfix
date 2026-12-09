-- =============================================================================
-- QuickFix Phase 2 Binding Seed Data (LOCAL AND TEST PROFILES ONLY)
-- Source of truth: docs/seed/phase-2-seed-data.md & docs/decision-register.md
-- Rules:
--   - All monetary values in integer paise (Rs 199 = 19900).
--   - All Hindi (hi) and Marathi (mr) labels seeded with NEEDS_REVIEW.
--   - All visit fees, warranty text, and bank/UPI values flagged PLACEHOLDER / TEST MODE.
--   - Idempotent via deterministic UUIDs + ON CONFLICT DO NOTHING (safe to re-run).
-- =============================================================================

-- -----------------------------------------------------------------------------
-- 1. Pilot Service Area: Azad Nagar, Andheri West, Mumbai 400053 (Asia/Kolkata)
-- -----------------------------------------------------------------------------
INSERT INTO service_areas (id, code, name, locality, city, state, pincode, timezone, centroid, active, version)
VALUES (
    '10000000-0000-4000-8000-000000000001',
    'mum-andheri-w-azad-nagar',
    'Azad Nagar, Andheri West',
    'Azad Nagar, Andheri West',
    'Mumbai',
    'Maharashtra',
    '400053',
    'Asia/Kolkata',
    ST_SetSRID(ST_MakePoint(72.8330, 19.1297), 4326)::geography,
    TRUE,
    1
) ON CONFLICT (id) DO NOTHING;

-- -----------------------------------------------------------------------------
-- 2. Service Categories (3)
-- -----------------------------------------------------------------------------
INSERT INTO service_categories (id, slug, display_order, active, icon_key, version) VALUES
    ('20000000-0000-4000-8000-000000000001', 'electrician', 1, TRUE, 'bolt', 1),
    ('20000000-0000-4000-8000-000000000002', 'plumber',     2, TRUE, 'wrench', 1),
    ('20000000-0000-4000-8000-000000000003', 'carpenter',   3, TRUE, 'hammer', 1)
ON CONFLICT (id) DO NOTHING;

INSERT INTO localised_labels (entity_type, entity_id, language_code, label_text, translation_review_status) VALUES
    ('CATEGORY', '20000000-0000-4000-8000-000000000001', 'en', 'Electrician', 'REVIEWED'),
    ('CATEGORY', '20000000-0000-4000-8000-000000000001', 'hi', 'इलेक्ट्रीशियन', 'NEEDS_REVIEW'),
    ('CATEGORY', '20000000-0000-4000-8000-000000000001', 'mr', 'इलेक्ट्रिशियन', 'NEEDS_REVIEW'),

    ('CATEGORY', '20000000-0000-4000-8000-000000000002', 'en', 'Plumber', 'REVIEWED'),
    ('CATEGORY', '20000000-0000-4000-8000-000000000002', 'hi', 'प्लंबर', 'NEEDS_REVIEW'),
    ('CATEGORY', '20000000-0000-4000-8000-000000000002', 'mr', 'प्लंबर', 'NEEDS_REVIEW'),

    ('CATEGORY', '20000000-0000-4000-8000-000000000003', 'en', 'Carpenter', 'REVIEWED'),
    ('CATEGORY', '20000000-0000-4000-8000-000000000003', 'hi', 'कारपेंटर', 'NEEDS_REVIEW'),
    ('CATEGORY', '20000000-0000-4000-8000-000000000003', 'mr', 'सुतार (कारपेंटर)', 'NEEDS_REVIEW')
ON CONFLICT (entity_type, entity_id, language_code) DO NOTHING;

-- -----------------------------------------------------------------------------
-- 3. Sub-Services (15)
-- -----------------------------------------------------------------------------
INSERT INTO services (id, category_id, slug, display_order, active, quote_policy, required_skill, version) VALUES
    -- Electrician
    ('30000000-0000-4000-8000-000000000001', '20000000-0000-4000-8000-000000000001', 'elec-fan',       1, TRUE, 'INSPECTION_THEN_QUOTE', 'ELECTRICIAN', 1),
    ('30000000-0000-4000-8000-000000000002', '20000000-0000-4000-8000-000000000001', 'elec-switch',    2, TRUE, 'INSPECTION_THEN_QUOTE', 'ELECTRICIAN', 1),
    ('30000000-0000-4000-8000-000000000003', '20000000-0000-4000-8000-000000000001', 'elec-light',     3, TRUE, 'INSPECTION_THEN_QUOTE', 'ELECTRICIAN', 1),
    ('30000000-0000-4000-8000-000000000004', '20000000-0000-4000-8000-000000000001', 'elec-wiring',    4, TRUE, 'INSPECTION_THEN_QUOTE', 'ELECTRICIAN', 1),
    ('30000000-0000-4000-8000-000000000005', '20000000-0000-4000-8000-000000000001', 'elec-geyser',    5, TRUE, 'INSPECTION_THEN_QUOTE', 'ELECTRICIAN', 1),
    -- Plumber
    ('30000000-0000-4000-8000-000000000006', '20000000-0000-4000-8000-000000000002', 'plum-tap',       1, TRUE, 'INSPECTION_THEN_QUOTE', 'PLUMBER',     1),
    ('30000000-0000-4000-8000-000000000007', '20000000-0000-4000-8000-000000000002', 'plum-leak',      2, TRUE, 'INSPECTION_THEN_QUOTE', 'PLUMBER',     1),
    ('30000000-0000-4000-8000-000000000008', '20000000-0000-4000-8000-000000000002', 'plum-drain',     3, TRUE, 'INSPECTION_THEN_QUOTE', 'PLUMBER',     1),
    ('30000000-0000-4000-8000-000000000009', '20000000-0000-4000-8000-000000000002', 'plum-bath',      4, TRUE, 'INSPECTION_THEN_QUOTE', 'PLUMBER',     1),
    ('30000000-0000-4000-8000-000000000010', '20000000-0000-4000-8000-000000000002', 'plum-tank',      5, TRUE, 'INSPECTION_THEN_QUOTE', 'PLUMBER',     1),
    -- Carpenter
    ('30000000-0000-4000-8000-000000000011', '20000000-0000-4000-8000-000000000003', 'carp-door',      1, TRUE, 'INSPECTION_THEN_QUOTE', 'CARPENTER',   1),
    ('30000000-0000-4000-8000-000000000012', '20000000-0000-4000-8000-000000000003', 'carp-furniture', 2, TRUE, 'INSPECTION_THEN_QUOTE', 'CARPENTER',   1),
    ('30000000-0000-4000-8000-000000000013', '20000000-0000-4000-8000-000000000003', 'carp-wardrobe',  3, TRUE, 'INSPECTION_THEN_QUOTE', 'CARPENTER',   1),
    ('30000000-0000-4000-8000-000000000014', '20000000-0000-4000-8000-000000000003', 'carp-assembly',  4, TRUE, 'INSPECTION_THEN_QUOTE', 'CARPENTER',   1),
    ('30000000-0000-4000-8000-000000000015', '20000000-0000-4000-8000-000000000003', 'carp-polish',    5, TRUE, 'INSPECTION_THEN_QUOTE', 'CARPENTER',   1)
ON CONFLICT (id) DO NOTHING;

INSERT INTO localised_labels (entity_type, entity_id, language_code, label_text, translation_review_status) VALUES
    -- Electrician sub-services
    ('SERVICE', '30000000-0000-4000-8000-000000000001', 'en', 'Fan repair and installation', 'REVIEWED'),
    ('SERVICE', '30000000-0000-4000-8000-000000000001', 'hi', 'पंखा रिपेयर और इंस्टॉलेशन', 'NEEDS_REVIEW'),
    ('SERVICE', '30000000-0000-4000-8000-000000000001', 'mr', 'पंखा दुरुस्ती आणि बसवणे', 'NEEDS_REVIEW'),

    ('SERVICE', '30000000-0000-4000-8000-000000000002', 'en', 'Switch and socket', 'REVIEWED'),
    ('SERVICE', '30000000-0000-4000-8000-000000000002', 'hi', 'स्विच और सॉकेट', 'NEEDS_REVIEW'),
    ('SERVICE', '30000000-0000-4000-8000-000000000002', 'mr', 'स्विच आणि सॉकेट', 'NEEDS_REVIEW'),

    ('SERVICE', '30000000-0000-4000-8000-000000000003', 'en', 'Lights and fittings', 'REVIEWED'),
    ('SERVICE', '30000000-0000-4000-8000-000000000003', 'hi', 'लाइट और फिटिंग', 'NEEDS_REVIEW'),
    ('SERVICE', '30000000-0000-4000-8000-000000000003', 'mr', 'लाईट आणि फिटिंग', 'NEEDS_REVIEW'),

    ('SERVICE', '30000000-0000-4000-8000-000000000004', 'en', 'Wiring, MCB and power problems', 'REVIEWED'),
    ('SERVICE', '30000000-0000-4000-8000-000000000004', 'hi', 'वायरिंग, MCB और बिजली की समस्या', 'NEEDS_REVIEW'),
    ('SERVICE', '30000000-0000-4000-8000-000000000004', 'mr', 'वायरिंग, MCB आणि वीज समस्या', 'NEEDS_REVIEW'),

    ('SERVICE', '30000000-0000-4000-8000-000000000005', 'en', 'Geyser and appliance electrical work', 'REVIEWED'),
    ('SERVICE', '30000000-0000-4000-8000-000000000005', 'hi', 'गीजर और उपकरण (बिजली संबंधी)', 'NEEDS_REVIEW'),
    ('SERVICE', '30000000-0000-4000-8000-000000000005', 'mr', 'गिझर आणि उपकरणे (विजेशी संबंधित)', 'NEEDS_REVIEW'),

    -- Plumber sub-services
    ('SERVICE', '30000000-0000-4000-8000-000000000006', 'en', 'Tap and mixer', 'REVIEWED'),
    ('SERVICE', '30000000-0000-4000-8000-000000000006', 'hi', 'नल और मिक्सर', 'NEEDS_REVIEW'),
    ('SERVICE', '30000000-0000-4000-8000-000000000006', 'mr', 'नळ आणि मिक्सर', 'NEEDS_REVIEW'),

    ('SERVICE', '30000000-0000-4000-8000-000000000007', 'en', 'Water leakage', 'REVIEWED'),
    ('SERVICE', '30000000-0000-4000-8000-000000000007', 'hi', 'पानी का रिसाव', 'NEEDS_REVIEW'),
    ('SERVICE', '30000000-0000-4000-8000-000000000007', 'mr', 'पाणी गळती', 'NEEDS_REVIEW'),

    ('SERVICE', '30000000-0000-4000-8000-000000000008', 'en', 'Drain and blockage', 'REVIEWED'),
    ('SERVICE', '30000000-0000-4000-8000-000000000008', 'hi', 'नाली और ब्लॉकेज', 'NEEDS_REVIEW'),
    ('SERVICE', '30000000-0000-4000-8000-000000000008', 'mr', 'निचरा आणि तुंबणे', 'NEEDS_REVIEW'),

    ('SERVICE', '30000000-0000-4000-8000-000000000009', 'en', 'Toilet and bathroom fittings', 'REVIEWED'),
    ('SERVICE', '30000000-0000-4000-8000-000000000009', 'hi', 'टॉयलेट और बाथरूम फिटिंग', 'NEEDS_REVIEW'),
    ('SERVICE', '30000000-0000-4000-8000-000000000009', 'mr', 'टॉयलेट आणि बाथरूम फिटिंग', 'NEEDS_REVIEW'),

    ('SERVICE', '30000000-0000-4000-8000-000000000010', 'en', 'Water tank, motor and pump', 'REVIEWED'),
    ('SERVICE', '30000000-0000-4000-8000-000000000010', 'hi', 'पानी की टंकी और मोटर/पंप', 'NEEDS_REVIEW'),
    ('SERVICE', '30000000-0000-4000-8000-000000000010', 'mr', 'पाण्याची टाकी आणि मोटर/पंप', 'NEEDS_REVIEW'),

    -- Carpenter sub-services
    ('SERVICE', '30000000-0000-4000-8000-000000000011', 'en', 'Door and lock', 'REVIEWED'),
    ('SERVICE', '30000000-0000-4000-8000-000000000011', 'hi', 'दरवाज़ा और ताला', 'NEEDS_REVIEW'),
    ('SERVICE', '30000000-0000-4000-8000-000000000011', 'mr', 'दरवाजा आणि कुलूप', 'NEEDS_REVIEW'),

    ('SERVICE', '30000000-0000-4000-8000-000000000012', 'en', 'Furniture repair', 'REVIEWED'),
    ('SERVICE', '30000000-0000-4000-8000-000000000012', 'hi', 'फर्नीचर रिपेयर', 'NEEDS_REVIEW'),
    ('SERVICE', '30000000-0000-4000-8000-000000000012', 'mr', 'फर्निचर दुरुस्ती', 'NEEDS_REVIEW'),

    ('SERVICE', '30000000-0000-4000-8000-000000000013', 'en', 'Wardrobe and drawers', 'REVIEWED'),
    ('SERVICE', '30000000-0000-4000-8000-000000000013', 'hi', 'अलमारी और दराज', 'NEEDS_REVIEW'),
    ('SERVICE', '30000000-0000-4000-8000-000000000013', 'mr', 'कपाट आणि ड्रॉवर', 'NEEDS_REVIEW'),

    ('SERVICE', '30000000-0000-4000-8000-000000000014', 'en', 'Assembly and installation', 'REVIEWED'),
    ('SERVICE', '30000000-0000-4000-8000-000000000014', 'hi', 'असेंबली और इंस्टॉलेशन', 'NEEDS_REVIEW'),
    ('SERVICE', '30000000-0000-4000-8000-000000000014', 'mr', 'जोडणी आणि बसवणे', 'NEEDS_REVIEW'),

    ('SERVICE', '30000000-0000-4000-8000-000000000015', 'en', 'Polish and minor carpentry', 'REVIEWED'),
    ('SERVICE', '30000000-0000-4000-8000-000000000015', 'hi', 'पॉलिश और छोटा कारपेंटरी काम', 'NEEDS_REVIEW'),
    ('SERVICE', '30000000-0000-4000-8000-000000000015', 'mr', 'पॉलिश आणि लहान सुतारकाम', 'NEEDS_REVIEW')
ON CONFLICT (entity_type, entity_id, language_code) DO NOTHING;

-- -----------------------------------------------------------------------------
-- 4. Issue Types (48)
-- -----------------------------------------------------------------------------
INSERT INTO service_issue_types (id, service_id, slug, display_order, active, version) VALUES
    -- elec-fan (4)
    ('40000000-0000-4000-8000-000000000001', '30000000-0000-4000-8000-000000000001', 'elec-fan-not-working',        1, TRUE, 1),
    ('40000000-0000-4000-8000-000000000002', '30000000-0000-4000-8000-000000000001', 'elec-fan-noise',              2, TRUE, 1),
    ('40000000-0000-4000-8000-000000000003', '30000000-0000-4000-8000-000000000001', 'elec-fan-slow',               3, TRUE, 1),
    ('40000000-0000-4000-8000-000000000004', '30000000-0000-4000-8000-000000000001', 'elec-fan-install',            4, TRUE, 1),
    -- elec-switch (3)
    ('40000000-0000-4000-8000-000000000005', '30000000-0000-4000-8000-000000000002', 'elec-switch-broken',          1, TRUE, 1),
    ('40000000-0000-4000-8000-000000000006', '30000000-0000-4000-8000-000000000002', 'elec-socket-dead',            2, TRUE, 1),
    ('40000000-0000-4000-8000-000000000007', '30000000-0000-4000-8000-000000000002', 'elec-switchboard-replace',    3, TRUE, 1),
    -- elec-light (3)
    ('40000000-0000-4000-8000-000000000008', '30000000-0000-4000-8000-000000000003', 'elec-light-dead',             1, TRUE, 1),
    ('40000000-0000-4000-8000-000000000009', '30000000-0000-4000-8000-000000000003', 'elec-light-replace',          2, TRUE, 1),
    ('40000000-0000-4000-8000-000000000010', '30000000-0000-4000-8000-000000000003', 'elec-light-install',          3, TRUE, 1),
    -- elec-wiring (4)
    ('40000000-0000-4000-8000-000000000011', '30000000-0000-4000-8000-000000000004', 'elec-wiring-tripping',        1, TRUE, 1),
    ('40000000-0000-4000-8000-000000000012', '30000000-0000-4000-8000-000000000004', 'elec-wiring-short-circuit',   2, TRUE, 1),
    ('40000000-0000-4000-8000-000000000013', '30000000-0000-4000-8000-000000000004', 'elec-wiring-partial-outage',  3, TRUE, 1),
    ('40000000-0000-4000-8000-000000000014', '30000000-0000-4000-8000-000000000004', 'elec-wiring-new-point',       4, TRUE, 1),
    -- elec-geyser (4)
    ('40000000-0000-4000-8000-000000000015', '30000000-0000-4000-8000-000000000005', 'elec-geyser-no-heat',         1, TRUE, 1),
    ('40000000-0000-4000-8000-000000000016', '30000000-0000-4000-8000-000000000005', 'elec-geyser-install',         2, TRUE, 1),
    ('40000000-0000-4000-8000-000000000017', '30000000-0000-4000-8000-000000000005', 'elec-doorbell-inverter',      3, TRUE, 1),
    ('40000000-0000-4000-8000-000000000018', '30000000-0000-4000-8000-000000000005', 'elec-earthing-check',         4, TRUE, 1),
    -- plum-tap (3)
    ('40000000-0000-4000-8000-000000000019', '30000000-0000-4000-8000-000000000006', 'plum-tap-leaking',            1, TRUE, 1),
    ('40000000-0000-4000-8000-000000000020', '30000000-0000-4000-8000-000000000006', 'plum-tap-replace',            2, TRUE, 1),
    ('40000000-0000-4000-8000-000000000021', '30000000-0000-4000-8000-000000000006', 'plum-tap-low-flow',           3, TRUE, 1),
    -- plum-leak (3)
    ('40000000-0000-4000-8000-000000000022', '30000000-0000-4000-8000-000000000007', 'plum-leak-pipe',              1, TRUE, 1),
    ('40000000-0000-4000-8000-000000000023', '30000000-0000-4000-8000-000000000007', 'plum-leak-wall',              2, TRUE, 1),
    ('40000000-0000-4000-8000-000000000024', '30000000-0000-4000-8000-000000000007', 'plum-leak-ceiling',           3, TRUE, 1),
    -- plum-drain (3)
    ('40000000-0000-4000-8000-000000000025', '30000000-0000-4000-8000-000000000008', 'plum-drain-sink',             1, TRUE, 1),
    ('40000000-0000-4000-8000-000000000026', '30000000-0000-4000-8000-000000000008', 'plum-drain-toilet',           2, TRUE, 1),
    ('40000000-0000-4000-8000-000000000027', '30000000-0000-4000-8000-000000000008', 'plum-drain-bathroom',         3, TRUE, 1),
    -- plum-bath (3)
    ('40000000-0000-4000-8000-000000000028', '30000000-0000-4000-8000-000000000009', 'plum-bath-flush',             1, TRUE, 1),
    ('40000000-0000-4000-8000-000000000029', '30000000-0000-4000-8000-000000000009', 'plum-bath-shower',            2, TRUE, 1),
    ('40000000-0000-4000-8000-000000000030', '30000000-0000-4000-8000-000000000009', 'plum-bath-install',           3, TRUE, 1),
    -- plum-tank (3)
    ('40000000-0000-4000-8000-000000000031', '30000000-0000-4000-8000-000000000010', 'plum-tank-motor',             1, TRUE, 1),
    ('40000000-0000-4000-8000-000000000032', '30000000-0000-4000-8000-000000000010', 'plum-tank-overflow',          2, TRUE, 1),
    ('40000000-0000-4000-8000-000000000033', '30000000-0000-4000-8000-000000000010', 'plum-tank-low-pressure',      3, TRUE, 1),
    -- carp-door (3)
    ('40000000-0000-4000-8000-000000000034', '30000000-0000-4000-8000-000000000011', 'carp-door-alignment',         1, TRUE, 1),
    ('40000000-0000-4000-8000-000000000035', '30000000-0000-4000-8000-000000000011', 'carp-door-lock',              2, TRUE, 1),
    ('40000000-0000-4000-8000-000000000036', '30000000-0000-4000-8000-000000000011', 'carp-door-hinge',             3, TRUE, 1),
    -- carp-furniture (3)
    ('40000000-0000-4000-8000-000000000037', '30000000-0000-4000-8000-000000000012', 'carp-furniture-bed',          1, TRUE, 1),
    ('40000000-0000-4000-8000-000000000038', '30000000-0000-4000-8000-000000000012', 'carp-furniture-table-chair',  2, TRUE, 1),
    ('40000000-0000-4000-8000-000000000039', '30000000-0000-4000-8000-000000000012', 'carp-furniture-sofa',         3, TRUE, 1),
    -- carp-wardrobe (3)
    ('40000000-0000-4000-8000-000000000040', '30000000-0000-4000-8000-000000000013', 'carp-wardrobe-drawer',        1, TRUE, 1),
    ('40000000-0000-4000-8000-000000000041', '30000000-0000-4000-8000-000000000013', 'carp-wardrobe-door',          2, TRUE, 1),
    ('40000000-0000-4000-8000-000000000042', '30000000-0000-4000-8000-000000000013', 'carp-wardrobe-shelf',         3, TRUE, 1),
    -- carp-assembly (3)
    ('40000000-0000-4000-8000-000000000043', '30000000-0000-4000-8000-000000000014', 'carp-assembly-flatpack',      1, TRUE, 1),
    ('40000000-0000-4000-8000-000000000044', '30000000-0000-4000-8000-000000000014', 'carp-assembly-curtain',       2, TRUE, 1),
    ('40000000-0000-4000-8000-000000000045', '30000000-0000-4000-8000-000000000014', 'carp-assembly-tv-mount',      3, TRUE, 1),
    -- carp-polish (3)
    ('40000000-0000-4000-8000-000000000046', '30000000-0000-4000-8000-000000000015', 'carp-polish-scratch',         1, TRUE, 1),
    ('40000000-0000-4000-8000-000000000047', '30000000-0000-4000-8000-000000000015', 'carp-polish-window',          2, TRUE, 1),
    ('40000000-0000-4000-8000-000000000048', '30000000-0000-4000-8000-000000000015', 'carp-polish-custom',          3, TRUE, 1)
ON CONFLICT (id) DO NOTHING;

INSERT INTO localised_labels (entity_type, entity_id, language_code, label_text, translation_review_status) VALUES
    -- elec-fan
    ('ISSUE_TYPE', '40000000-0000-4000-8000-000000000001', 'en', 'Fan not working', 'REVIEWED'),
    ('ISSUE_TYPE', '40000000-0000-4000-8000-000000000001', 'hi', 'पंखा नहीं चल रहा', 'NEEDS_REVIEW'),
    ('ISSUE_TYPE', '40000000-0000-4000-8000-000000000001', 'mr', 'पंखा चालत नाही', 'NEEDS_REVIEW'),
    ('ISSUE_TYPE', '40000000-0000-4000-8000-000000000002', 'en', 'Fan making noise', 'REVIEWED'),
    ('ISSUE_TYPE', '40000000-0000-4000-8000-000000000002', 'hi', 'पंखे से आवाज़ आ रही है', 'NEEDS_REVIEW'),
    ('ISSUE_TYPE', '40000000-0000-4000-8000-000000000002', 'mr', 'पंख्याचा आवाज येत आहे', 'NEEDS_REVIEW'),
    ('ISSUE_TYPE', '40000000-0000-4000-8000-000000000003', 'en', 'Fan speed is slow', 'REVIEWED'),
    ('ISSUE_TYPE', '40000000-0000-4000-8000-000000000003', 'hi', 'पंखे की स्पीड कम है', 'NEEDS_REVIEW'),
    ('ISSUE_TYPE', '40000000-0000-4000-8000-000000000003', 'mr', 'पंख्याचा वेग कमी आहे', 'NEEDS_REVIEW'),
    ('ISSUE_TYPE', '40000000-0000-4000-8000-000000000004', 'en', 'New fan installation', 'REVIEWED'),
    ('ISSUE_TYPE', '40000000-0000-4000-8000-000000000004', 'hi', 'नया पंखा लगवाना है', 'NEEDS_REVIEW'),
    ('ISSUE_TYPE', '40000000-0000-4000-8000-000000000004', 'mr', 'नवीन पंखा बसवायचा आहे', 'NEEDS_REVIEW'),
    -- elec-switch
    ('ISSUE_TYPE', '40000000-0000-4000-8000-000000000005', 'en', 'Switch broken or sparking', 'REVIEWED'),
    ('ISSUE_TYPE', '40000000-0000-4000-8000-000000000005', 'hi', 'स्विच टूटा है या चिंगारी निकल रही है', 'NEEDS_REVIEW'),
    ('ISSUE_TYPE', '40000000-0000-4000-8000-000000000005', 'mr', 'स्विच तुटला आहे किंवा ठिणग्या येत आहेत', 'NEEDS_REVIEW'),
    ('ISSUE_TYPE', '40000000-0000-4000-8000-000000000006', 'en', 'Socket not working', 'REVIEWED'),
    ('ISSUE_TYPE', '40000000-0000-4000-8000-000000000006', 'hi', 'सॉकेट काम नहीं कर रहा', 'NEEDS_REVIEW'),
    ('ISSUE_TYPE', '40000000-0000-4000-8000-000000000006', 'mr', 'सॉकेट चालत नाही', 'NEEDS_REVIEW'),
    ('ISSUE_TYPE', '40000000-0000-4000-8000-000000000007', 'en', 'Replace switch board', 'REVIEWED'),
    ('ISSUE_TYPE', '40000000-0000-4000-8000-000000000007', 'hi', 'स्विच बोर्ड बदलना है', 'NEEDS_REVIEW'),
    ('ISSUE_TYPE', '40000000-0000-4000-8000-000000000007', 'mr', 'स्विच बोर्ड बदलायचा आहे', 'NEEDS_REVIEW'),
    -- elec-light
    ('ISSUE_TYPE', '40000000-0000-4000-8000-000000000008', 'en', 'Light not working', 'REVIEWED'),
    ('ISSUE_TYPE', '40000000-0000-4000-8000-000000000008', 'hi', 'लाइट नहीं जल रही', 'NEEDS_REVIEW'),
    ('ISSUE_TYPE', '40000000-0000-4000-8000-000000000008', 'mr', 'लाईट लागत नाही', 'NEEDS_REVIEW'),
    ('ISSUE_TYPE', '40000000-0000-4000-8000-000000000009', 'en', 'Replace tube, LED or holder', 'REVIEWED'),
    ('ISSUE_TYPE', '40000000-0000-4000-8000-000000000009', 'hi', 'ट्यूब, एलईडी या होल्डर बदलना है', 'NEEDS_REVIEW'),
    ('ISSUE_TYPE', '40000000-0000-4000-8000-000000000009', 'mr', 'ट्यूब, एलईडी किंवा होल्डर बदलायचा आहे', 'NEEDS_REVIEW'),
    ('ISSUE_TYPE', '40000000-0000-4000-8000-000000000010', 'en', 'Install new light or chandelier', 'REVIEWED'),
    ('ISSUE_TYPE', '40000000-0000-4000-8000-000000000010', 'hi', 'नई लाइट या झूमर लगवाना है', 'NEEDS_REVIEW'),
    ('ISSUE_TYPE', '40000000-0000-4000-8000-000000000010', 'mr', 'नवीन लाईट किंवा झुंबर बसवायचे आहे', 'NEEDS_REVIEW'),
    -- elec-wiring
    ('ISSUE_TYPE', '40000000-0000-4000-8000-000000000011', 'en', 'Power keeps tripping', 'REVIEWED'),
    ('ISSUE_TYPE', '40000000-0000-4000-8000-000000000011', 'hi', 'बिजली बार-बार ट्रिप हो रही है', 'NEEDS_REVIEW'),
    ('ISSUE_TYPE', '40000000-0000-4000-8000-000000000011', 'mr', 'वीज वारंवार ट्रिप होत आहे', 'NEEDS_REVIEW'),
    ('ISSUE_TYPE', '40000000-0000-4000-8000-000000000012', 'en', 'Short circuit or burning smell', 'REVIEWED'),
    ('ISSUE_TYPE', '40000000-0000-4000-8000-000000000012', 'hi', 'शॉर्ट सर्किट या जलने की बदबू', 'NEEDS_REVIEW'),
    ('ISSUE_TYPE', '40000000-0000-4000-8000-000000000012', 'mr', 'शॉर्ट सर्किट किंवा जळाल्याचा वास', 'NEEDS_REVIEW'),
    ('ISSUE_TYPE', '40000000-0000-4000-8000-000000000013', 'en', 'No power in part of the house', 'REVIEWED'),
    ('ISSUE_TYPE', '40000000-0000-4000-8000-000000000013', 'hi', 'घर के कुछ हिस्से में बिजली नहीं है', 'NEEDS_REVIEW'),
    ('ISSUE_TYPE', '40000000-0000-4000-8000-000000000013', 'mr', 'घरातील काही भागात वीज नाही', 'NEEDS_REVIEW'),
    ('ISSUE_TYPE', '40000000-0000-4000-8000-000000000014', 'en', 'New point or wiring work', 'REVIEWED'),
    ('ISSUE_TYPE', '40000000-0000-4000-8000-000000000014', 'hi', 'नया पॉइंट या वायरिंग का काम', 'NEEDS_REVIEW'),
    ('ISSUE_TYPE', '40000000-0000-4000-8000-000000000014', 'mr', 'नवीन पॉइंट किंवा वायरिंगचे काम', 'NEEDS_REVIEW'),
    -- elec-geyser
    ('ISSUE_TYPE', '40000000-0000-4000-8000-000000000015', 'en', 'Geyser not heating', 'REVIEWED'),
    ('ISSUE_TYPE', '40000000-0000-4000-8000-000000000015', 'hi', 'गीजर गरम नहीं कर रहा', 'NEEDS_REVIEW'),
    ('ISSUE_TYPE', '40000000-0000-4000-8000-000000000015', 'mr', 'गिझर गरम होत नाही', 'NEEDS_REVIEW'),
    ('ISSUE_TYPE', '40000000-0000-4000-8000-000000000016', 'en', 'Install geyser', 'REVIEWED'),
    ('ISSUE_TYPE', '40000000-0000-4000-8000-000000000016', 'hi', 'गीजर लगवाना है', 'NEEDS_REVIEW'),
    ('ISSUE_TYPE', '40000000-0000-4000-8000-000000000016', 'mr', 'गिझर बसवायचा आहे', 'NEEDS_REVIEW'),
    ('ISSUE_TYPE', '40000000-0000-4000-8000-000000000017', 'en', 'Doorbell or inverter problem', 'REVIEWED'),
    ('ISSUE_TYPE', '40000000-0000-4000-8000-000000000017', 'hi', 'डोरबेल या इन्वर्टर की समस्या', 'NEEDS_REVIEW'),
    ('ISSUE_TYPE', '40000000-0000-4000-8000-000000000017', 'mr', 'डोअरबेल किंवा इन्व्हर्टर समस्या', 'NEEDS_REVIEW'),
    ('ISSUE_TYPE', '40000000-0000-4000-8000-000000000018', 'en', 'Earthing check', 'REVIEWED'),
    ('ISSUE_TYPE', '40000000-0000-4000-8000-000000000018', 'hi', 'अर्थिंग की जांच', 'NEEDS_REVIEW'),
    ('ISSUE_TYPE', '40000000-0000-4000-8000-000000000018', 'mr', 'अर्थिंग तपासणी', 'NEEDS_REVIEW'),
    -- plum-tap
    ('ISSUE_TYPE', '40000000-0000-4000-8000-000000000019', 'en', 'Tap is leaking', 'REVIEWED'),
    ('ISSUE_TYPE', '40000000-0000-4000-8000-000000000019', 'hi', 'नल से पानी टपक रहा है', 'NEEDS_REVIEW'),
    ('ISSUE_TYPE', '40000000-0000-4000-8000-000000000019', 'mr', 'नळ गळत आहे', 'NEEDS_REVIEW'),
    ('ISSUE_TYPE', '40000000-0000-4000-8000-000000000020', 'en', 'Replace tap or mixer', 'REVIEWED'),
    ('ISSUE_TYPE', '40000000-0000-4000-8000-000000000020', 'hi', 'नल या मिक्सर बदलना है', 'NEEDS_REVIEW'),
    ('ISSUE_TYPE', '40000000-0000-4000-8000-000000000020', 'mr', 'नळ किंवा मिक्सर बदलायचा आहे', 'NEEDS_REVIEW'),
    ('ISSUE_TYPE', '40000000-0000-4000-8000-000000000021', 'en', 'Low water flow from tap', 'REVIEWED'),
    ('ISSUE_TYPE', '40000000-0000-4000-8000-000000000021', 'hi', 'नल में पानी कम आ रहा है', 'NEEDS_REVIEW'),
    ('ISSUE_TYPE', '40000000-0000-4000-8000-000000000021', 'mr', 'नळाला पाणी कमी येते', 'NEEDS_REVIEW'),
    -- plum-leak
    ('ISSUE_TYPE', '40000000-0000-4000-8000-000000000022', 'en', 'Pipe leakage', 'REVIEWED'),
    ('ISSUE_TYPE', '40000000-0000-4000-8000-000000000022', 'hi', 'पाइप से पानी लीक हो रहा है', 'NEEDS_REVIEW'),
    ('ISSUE_TYPE', '40000000-0000-4000-8000-000000000022', 'mr', 'पाईपमधून पाणी गळत आहे', 'NEEDS_REVIEW'),
    ('ISSUE_TYPE', '40000000-0000-4000-8000-000000000023', 'en', 'Wall dampness or seepage', 'REVIEWED'),
    ('ISSUE_TYPE', '40000000-0000-4000-8000-000000000023', 'hi', 'दीवार में सीलन या रिसाव', 'NEEDS_REVIEW'),
    ('ISSUE_TYPE', '40000000-0000-4000-8000-000000000023', 'mr', 'भिंतीत ओलावा किंवा पाझर', 'NEEDS_REVIEW'),
    ('ISSUE_TYPE', '40000000-0000-4000-8000-000000000024', 'en', 'Ceiling leakage', 'REVIEWED'),
    ('ISSUE_TYPE', '40000000-0000-4000-8000-000000000024', 'hi', 'छत से पानी टपक रहा है', 'NEEDS_REVIEW'),
    ('ISSUE_TYPE', '40000000-0000-4000-8000-000000000024', 'mr', 'छतातून पाणी गळत आहे', 'NEEDS_REVIEW'),
    -- plum-drain
    ('ISSUE_TYPE', '40000000-0000-4000-8000-000000000025', 'en', 'Kitchen sink blocked', 'REVIEWED'),
    ('ISSUE_TYPE', '40000000-0000-4000-8000-000000000025', 'hi', 'किचन सिंक जाम है', 'NEEDS_REVIEW'),
    ('ISSUE_TYPE', '40000000-0000-4000-8000-000000000025', 'mr', 'किचन सिंक तुंबले आहे', 'NEEDS_REVIEW'),
    ('ISSUE_TYPE', '40000000-0000-4000-8000-000000000026', 'en', 'Toilet or commode blocked', 'REVIEWED'),
    ('ISSUE_TYPE', '40000000-0000-4000-8000-000000000026', 'hi', 'टॉयलेट या कमोड जाम है', 'NEEDS_REVIEW'),
    ('ISSUE_TYPE', '40000000-0000-4000-8000-000000000026', 'mr', 'टॉयलेट किंवा कमोड तुंबले आहे', 'NEEDS_REVIEW'),
    ('ISSUE_TYPE', '40000000-0000-4000-8000-000000000027', 'en', 'Bathroom drain is slow', 'REVIEWED'),
    ('ISSUE_TYPE', '40000000-0000-4000-8000-000000000027', 'hi', 'बाथरूम की नाली धीमी है', 'NEEDS_REVIEW'),
    ('ISSUE_TYPE', '40000000-0000-4000-8000-000000000027', 'mr', 'बाथरूमचा निचरा हळू आहे', 'NEEDS_REVIEW'),
    -- plum-bath
    ('ISSUE_TYPE', '40000000-0000-4000-8000-000000000028', 'en', 'Flush tank problem', 'REVIEWED'),
    ('ISSUE_TYPE', '40000000-0000-4000-8000-000000000028', 'hi', 'फ्लश टैंक की समस्या', 'NEEDS_REVIEW'),
    ('ISSUE_TYPE', '40000000-0000-4000-8000-000000000028', 'mr', 'फ्लश टँक समस्या', 'NEEDS_REVIEW'),
    ('ISSUE_TYPE', '40000000-0000-4000-8000-000000000029', 'en', 'Fix shower or health faucet', 'REVIEWED'),
    ('ISSUE_TYPE', '40000000-0000-4000-8000-000000000029', 'hi', 'शॉवर या हेल्थ फॉसेट ठीक करना है', 'NEEDS_REVIEW'),
    ('ISSUE_TYPE', '40000000-0000-4000-8000-000000000029', 'mr', 'शॉवर किंवा हेल्थ फॉसेट दुरुस्त करायचा आहे', 'NEEDS_REVIEW'),
    ('ISSUE_TYPE', '40000000-0000-4000-8000-000000000030', 'en', 'Install commode or wash basin', 'REVIEWED'),
    ('ISSUE_TYPE', '40000000-0000-4000-8000-000000000030', 'hi', 'कमोड या वॉश बेसिन लगवाना है', 'NEEDS_REVIEW'),
    ('ISSUE_TYPE', '40000000-0000-4000-8000-000000000030', 'mr', 'कमोड किंवा वॉश बेसिन बसवायचे आहे', 'NEEDS_REVIEW'),
    -- plum-tank
    ('ISSUE_TYPE', '40000000-0000-4000-8000-000000000031', 'en', 'Water motor not working', 'REVIEWED'),
    ('ISSUE_TYPE', '40000000-0000-4000-8000-000000000031', 'hi', 'पानी की मोटर नहीं चल रही', 'NEEDS_REVIEW'),
    ('ISSUE_TYPE', '40000000-0000-4000-8000-000000000031', 'mr', 'पाण्याची मोटर चालत नाही', 'NEEDS_REVIEW'),
    ('ISSUE_TYPE', '40000000-0000-4000-8000-000000000032', 'en', 'Tank overflow or float valve issue', 'REVIEWED'),
    ('ISSUE_TYPE', '40000000-0000-4000-8000-000000000032', 'hi', 'टंकी ओवरफ्लो या फ्लोट वाल्व की समस्या', 'NEEDS_REVIEW'),
    ('ISSUE_TYPE', '40000000-0000-4000-8000-000000000032', 'mr', 'टाकी ओव्हरफ्लो किंवा फ्लोट व्हॉल्व्ह समस्या', 'NEEDS_REVIEW'),
    ('ISSUE_TYPE', '40000000-0000-4000-8000-000000000033', 'en', 'Low water pressure', 'REVIEWED'),
    ('ISSUE_TYPE', '40000000-0000-4000-8000-000000000033', 'hi', 'पानी का प्रेशर कम है', 'NEEDS_REVIEW'),
    ('ISSUE_TYPE', '40000000-0000-4000-8000-000000000033', 'mr', 'पाण्याचा दाब कमी आहे', 'NEEDS_REVIEW'),
    -- carp-door
    ('ISSUE_TYPE', '40000000-0000-4000-8000-000000000034', 'en', 'Door does not close properly', 'REVIEWED'),
    ('ISSUE_TYPE', '40000000-0000-4000-8000-000000000034', 'hi', 'दरवाज़ा ठीक से बंद नहीं होता', 'NEEDS_REVIEW'),
    ('ISSUE_TYPE', '40000000-0000-4000-8000-000000000034', 'mr', 'दरवाजा नीट बंद होत नाही', 'NEEDS_REVIEW'),
    ('ISSUE_TYPE', '40000000-0000-4000-8000-000000000035', 'en', 'Repair or replace lock or latch', 'REVIEWED'),
    ('ISSUE_TYPE', '40000000-0000-4000-8000-000000000035', 'hi', 'ताला या कुंडी ठीक करना या बदलना है', 'NEEDS_REVIEW'),
    ('ISSUE_TYPE', '40000000-0000-4000-8000-000000000035', 'mr', 'कुलूप किंवा कडी दुरुस्त करायची किंवा बदलायची आहे', 'NEEDS_REVIEW'),
    ('ISSUE_TYPE', '40000000-0000-4000-8000-000000000036', 'en', 'Replace hinge or handle', 'REVIEWED'),
    ('ISSUE_TYPE', '40000000-0000-4000-8000-000000000036', 'hi', 'कब्ज़ा या हैंडल बदलना है', 'NEEDS_REVIEW'),
    ('ISSUE_TYPE', '40000000-0000-4000-8000-000000000036', 'mr', 'बिजागरी किंवा हँडल बदलायचे आहे', 'NEEDS_REVIEW'),
    -- carp-furniture
    ('ISSUE_TYPE', '40000000-0000-4000-8000-000000000037', 'en', 'Bed or cot repair', 'REVIEWED'),
    ('ISSUE_TYPE', '40000000-0000-4000-8000-000000000037', 'hi', 'पलंग की मरम्मत', 'NEEDS_REVIEW'),
    ('ISSUE_TYPE', '40000000-0000-4000-8000-000000000037', 'mr', 'पलंग दुरुस्ती', 'NEEDS_REVIEW'),
    ('ISSUE_TYPE', '40000000-0000-4000-8000-000000000038', 'en', 'Table or chair repair', 'REVIEWED'),
    ('ISSUE_TYPE', '40000000-0000-4000-8000-000000000038', 'hi', 'टेबल या कुर्सी की मरम्मत', 'NEEDS_REVIEW'),
    ('ISSUE_TYPE', '40000000-0000-4000-8000-000000000038', 'mr', 'टेबल किंवा खुर्ची दुरुस्ती', 'NEEDS_REVIEW'),
    ('ISSUE_TYPE', '40000000-0000-4000-8000-000000000039', 'en', 'Sofa wooden frame repair', 'REVIEWED'),
    ('ISSUE_TYPE', '40000000-0000-4000-8000-000000000039', 'hi', 'सोफे के लकड़ी के ढाँचे की मरम्मत', 'NEEDS_REVIEW'),
    ('ISSUE_TYPE', '40000000-0000-4000-8000-000000000039', 'mr', 'सोफ्याच्या लाकडी चौकटीची दुरुस्ती', 'NEEDS_REVIEW'),
    -- carp-wardrobe
    ('ISSUE_TYPE', '40000000-0000-4000-8000-000000000040', 'en', 'Drawer stuck or broken', 'REVIEWED'),
    ('ISSUE_TYPE', '40000000-0000-4000-8000-000000000040', 'hi', 'दराज अटकी या टूटी है', 'NEEDS_REVIEW'),
    ('ISSUE_TYPE', '40000000-0000-4000-8000-000000000040', 'mr', 'ड्रॉवर अडकला किंवा तुटला आहे', 'NEEDS_REVIEW'),
    ('ISSUE_TYPE', '40000000-0000-4000-8000-000000000041', 'en', 'Wardrobe door or channel fix', 'REVIEWED'),
    ('ISSUE_TYPE', '40000000-0000-4000-8000-000000000041', 'hi', 'अलमारी का दरवाज़ा या चैनल ठीक करना है', 'NEEDS_REVIEW'),
    ('ISSUE_TYPE', '40000000-0000-4000-8000-000000000041', 'mr', 'कपाटाचा दरवाजा किंवा चॅनेल दुरुस्त करायचा आहे', 'NEEDS_REVIEW'),
    ('ISSUE_TYPE', '40000000-0000-4000-8000-000000000042', 'en', 'Shelf installation', 'REVIEWED'),
    ('ISSUE_TYPE', '40000000-0000-4000-8000-000000000042', 'hi', 'शेल्फ लगवाना है', 'NEEDS_REVIEW'),
    ('ISSUE_TYPE', '40000000-0000-4000-8000-000000000042', 'mr', 'शेल्फ बसवायचे आहे', 'NEEDS_REVIEW'),
    -- carp-assembly
    ('ISSUE_TYPE', '40000000-0000-4000-8000-000000000043', 'en', 'Assemble flat-pack furniture', 'REVIEWED'),
    ('ISSUE_TYPE', '40000000-0000-4000-8000-000000000043', 'hi', 'फ्लैट-पैक फर्नीचर जोड़ना है', 'NEEDS_REVIEW'),
    ('ISSUE_TYPE', '40000000-0000-4000-8000-000000000043', 'mr', 'फ्लॅट-पॅक फर्निचर जोडायचे आहे', 'NEEDS_REVIEW'),
    ('ISSUE_TYPE', '40000000-0000-4000-8000-000000000044', 'en', 'Curtain rod or wall hanging', 'REVIEWED'),
    ('ISSUE_TYPE', '40000000-0000-4000-8000-000000000044', 'hi', 'पर्दे की रॉड या दीवार पर सामान लगाना है', 'NEEDS_REVIEW'),
    ('ISSUE_TYPE', '40000000-0000-4000-8000-000000000044', 'mr', 'पडद्याची रॉड किंवा भिंतीवर वस्तू लावायच्या आहेत', 'NEEDS_REVIEW'),
    ('ISSUE_TYPE', '40000000-0000-4000-8000-000000000045', 'en', 'TV unit or wall mount', 'REVIEWED'),
    ('ISSUE_TYPE', '40000000-0000-4000-8000-000000000045', 'hi', 'टीवी यूनिट या वॉल माउंट', 'NEEDS_REVIEW'),
    ('ISSUE_TYPE', '40000000-0000-4000-8000-000000000045', 'mr', 'टीव्ही युनिट किंवा वॉल माउंट', 'NEEDS_REVIEW'),
    -- carp-polish
    ('ISSUE_TYPE', '40000000-0000-4000-8000-000000000046', 'en', 'Polish or scratch repair', 'REVIEWED'),
    ('ISSUE_TYPE', '40000000-0000-4000-8000-000000000046', 'hi', 'पॉलिश या खरोंच की मरम्मत', 'NEEDS_REVIEW'),
    ('ISSUE_TYPE', '40000000-0000-4000-8000-000000000046', 'mr', 'पॉलिश किंवा ओरखडे दुरुस्ती', 'NEEDS_REVIEW'),
    ('ISSUE_TYPE', '40000000-0000-4000-8000-000000000047', 'en', 'Window frame repair', 'REVIEWED'),
    ('ISSUE_TYPE', '40000000-0000-4000-8000-000000000047', 'hi', 'खिड़की के फ्रेम की मरम्मत', 'NEEDS_REVIEW'),
    ('ISSUE_TYPE', '40000000-0000-4000-8000-000000000047', 'mr', 'खिडकीच्या चौकटीची दुरुस्ती', 'NEEDS_REVIEW'),
    ('ISSUE_TYPE', '40000000-0000-4000-8000-000000000048', 'en', 'Small custom work (quote on visit)', 'REVIEWED'),
    ('ISSUE_TYPE', '40000000-0000-4000-8000-000000000048', 'hi', 'छोटा कस्टम काम (विज़िट पर कोटेशन)', 'NEEDS_REVIEW'),
    ('ISSUE_TYPE', '40000000-0000-4000-8000-000000000048', 'mr', 'लहान कस्टम काम (भेटीत कोटेशन)', 'NEEDS_REVIEW')
ON CONFLICT (entity_type, entity_id, language_code) DO NOTHING;

-- -----------------------------------------------------------------------------
-- 5. Visiting Fees (Integer Paise, PLACEHOLDER / TEST MODE, Adjustable in Quote)
-- -----------------------------------------------------------------------------
INSERT INTO service_fee_configs (
    id, service_id, area_id, version, visiting_fee_paise, enabled, commissionable_flag,
    visit_fee_adjustable_in_quote, is_placeholder_fee, display_note,
    effective_from, approval_status, change_reason
) VALUES
    ('50000000-0000-4000-8000-000000000001', '30000000-0000-4000-8000-000000000001', NULL, 1, 19900, TRUE, FALSE, TRUE, TRUE, 'PLACEHOLDER (TEST MODE): Paid directly to technician; adjusted against approved labour.', '2026-01-01T00:00:00Z', 'APPROVED', 'Phase 2 binding placeholder seed'),
    ('50000000-0000-4000-8000-000000000002', '30000000-0000-4000-8000-000000000002', NULL, 1, 19900, TRUE, FALSE, TRUE, TRUE, 'PLACEHOLDER (TEST MODE): Paid directly to technician; adjusted against approved labour.', '2026-01-01T00:00:00Z', 'APPROVED', 'Phase 2 binding placeholder seed'),
    ('50000000-0000-4000-8000-000000000003', '30000000-0000-4000-8000-000000000003', NULL, 1, 19900, TRUE, FALSE, TRUE, TRUE, 'PLACEHOLDER (TEST MODE): Paid directly to technician; adjusted against approved labour.', '2026-01-01T00:00:00Z', 'APPROVED', 'Phase 2 binding placeholder seed'),
    ('50000000-0000-4000-8000-000000000004', '30000000-0000-4000-8000-000000000004', NULL, 1, 24900, TRUE, FALSE, TRUE, TRUE, 'PLACEHOLDER (TEST MODE): Paid directly to technician; adjusted against approved labour.', '2026-01-01T00:00:00Z', 'APPROVED', 'Phase 2 binding placeholder seed'),
    ('50000000-0000-4000-8000-000000000005', '30000000-0000-4000-8000-000000000005', NULL, 1, 24900, TRUE, FALSE, TRUE, TRUE, 'PLACEHOLDER (TEST MODE): Paid directly to technician; adjusted against approved labour.', '2026-01-01T00:00:00Z', 'APPROVED', 'Phase 2 binding placeholder seed'),
    ('50000000-0000-4000-8000-000000000006', '30000000-0000-4000-8000-000000000006', NULL, 1, 24900, TRUE, FALSE, TRUE, TRUE, 'PLACEHOLDER (TEST MODE): Paid directly to technician; adjusted against approved labour.', '2026-01-01T00:00:00Z', 'APPROVED', 'Phase 2 binding placeholder seed'),
    ('50000000-0000-4000-8000-000000000007', '30000000-0000-4000-8000-000000000007', NULL, 1, 29900, TRUE, FALSE, TRUE, TRUE, 'PLACEHOLDER (TEST MODE): Paid directly to technician; adjusted against approved labour.', '2026-01-01T00:00:00Z', 'APPROVED', 'Phase 2 binding placeholder seed'),
    ('50000000-0000-4000-8000-000000000008', '30000000-0000-4000-8000-000000000008', NULL, 1, 29900, TRUE, FALSE, TRUE, TRUE, 'PLACEHOLDER (TEST MODE): Paid directly to technician; adjusted against approved labour.', '2026-01-01T00:00:00Z', 'APPROVED', 'Phase 2 binding placeholder seed'),
    ('50000000-0000-4000-8000-000000000009', '30000000-0000-4000-8000-000000000009', NULL, 1, 24900, TRUE, FALSE, TRUE, TRUE, 'PLACEHOLDER (TEST MODE): Paid directly to technician; adjusted against approved labour.', '2026-01-01T00:00:00Z', 'APPROVED', 'Phase 2 binding placeholder seed'),
    ('50000000-0000-4000-8000-000000000010', '30000000-0000-4000-8000-000000000010', NULL, 1, 24900, TRUE, FALSE, TRUE, TRUE, 'PLACEHOLDER (TEST MODE): Paid directly to technician; adjusted against approved labour.', '2026-01-01T00:00:00Z', 'APPROVED', 'Phase 2 binding placeholder seed'),
    ('50000000-0000-4000-8000-000000000011', '30000000-0000-4000-8000-000000000011', NULL, 1, 29900, TRUE, FALSE, TRUE, TRUE, 'PLACEHOLDER (TEST MODE): Paid directly to technician; adjusted against approved labour.', '2026-01-01T00:00:00Z', 'APPROVED', 'Phase 2 binding placeholder seed'),
    ('50000000-0000-4000-8000-000000000012', '30000000-0000-4000-8000-000000000012', NULL, 1, 29900, TRUE, FALSE, TRUE, TRUE, 'PLACEHOLDER (TEST MODE): Paid directly to technician; adjusted against approved labour.', '2026-01-01T00:00:00Z', 'APPROVED', 'Phase 2 binding placeholder seed'),
    ('50000000-0000-4000-8000-000000000013', '30000000-0000-4000-8000-000000000013', NULL, 1, 29900, TRUE, FALSE, TRUE, TRUE, 'PLACEHOLDER (TEST MODE): Paid directly to technician; adjusted against approved labour.', '2026-01-01T00:00:00Z', 'APPROVED', 'Phase 2 binding placeholder seed'),
    ('50000000-0000-4000-8000-000000000014', '30000000-0000-4000-8000-000000000014', NULL, 1, 29900, TRUE, FALSE, TRUE, TRUE, 'PLACEHOLDER (TEST MODE): Paid directly to technician; adjusted against approved labour.', '2026-01-01T00:00:00Z', 'APPROVED', 'Phase 2 binding placeholder seed'),
    ('50000000-0000-4000-8000-000000000015', '30000000-0000-4000-8000-000000000015', NULL, 1, 34900, TRUE, FALSE, TRUE, TRUE, 'PLACEHOLDER (TEST MODE): Paid directly to technician; adjusted against approved labour.', '2026-01-01T00:00:00Z', 'APPROVED', 'Phase 2 binding placeholder seed')
ON CONFLICT (id) DO NOTHING;

-- -----------------------------------------------------------------------------
-- 6. Global Commission Rule (12% = 1200 bps, range 500..2500 bps, labour only)
-- -----------------------------------------------------------------------------
INSERT INTO commission_rules (
    id, scope_type, version, rate_bps, min_allowed_bps, max_allowed_bps, repeat_rate_bps,
    include_visit_fee_in_base, include_materials_in_base, effective_from, approval_status, change_reason
) VALUES (
    '60000000-0000-4000-8000-000000000001',
    'GLOBAL',
    1,
    1200,
    500,
    2500,
    NULL,
    FALSE,
    FALSE,
    '2026-01-01T00:00:00Z',
    'APPROVED',
    'Phase 0/2 binding global commission default (12%, labour-only, range 5%-25%, no initial overrides)'
) ON CONFLICT (id) DO NOTHING;

-- -----------------------------------------------------------------------------
-- 7. Cancellation & No-Show Policies (All 4 Actor Types — Fees DISABLED)
-- -----------------------------------------------------------------------------
INSERT INTO cancellation_policies (
    id, actor_type, version, fee_enabled, free_window_minutes, no_show_wait_minutes,
    late_fee_paise, late_fee_bps_of_visit_fee, collection_mode,
    tech_cancel_review_threshold, tech_cancel_review_window_days,
    notification_text, effective_from, approval_status, change_reason
) VALUES
    (
        '70000000-0000-4000-8000-000000000001',
        'CUSTOMER_CANCELLATION',
        1,
        FALSE,
        0,
        15,
        0,
        5000,
        'RECORDED_MANUAL',
        NULL,
        NULL,
        'Free before acceptance and before technician is en route. Late cancellation fees are currently disabled (suggested future value: 50% of visit fee, recorded for manual collection only).',
        '2026-01-01T00:00:00Z',
        'APPROVED',
        'Phase 2 binding default: customer cancellation fees disabled'
    ),
    (
        '70000000-0000-4000-8000-000000000002',
        'CUSTOMER_NO_SHOW',
        1,
        FALSE,
        0,
        15,
        0,
        10000,
        'RECORDED_MANUAL',
        NULL,
        NULL,
        'Technician waits 15 minutes after arrival. Customer no-show fees are currently disabled and recorded as CUSTOMER_NO_SHOW for analysis (suggested future value: 100% of visit fee, manual collection only).',
        '2026-01-01T00:00:00Z',
        'APPROVED',
        'Phase 2 binding default: customer no-show fees disabled, 15m wait'
    ),
    (
        '70000000-0000-4000-8000-000000000003',
        'TECHNICIAN_CANCELLATION',
        1,
        FALSE,
        0,
        15,
        0,
        0,
        'RECORDED_MANUAL',
        3,
        7,
        'No charge to customer; triggers immediate reassignment. Counts against technician reliability; 3 cancellations in 7 days opens admin review.',
        '2026-01-01T00:00:00Z',
        'APPROVED',
        'Phase 2 binding default: technician cancellation triggers reassignment and 3-in-7-days review'
    ),
    (
        '70000000-0000-4000-8000-000000000004',
        'TECHNICIAN_NO_SHOW',
        1,
        FALSE,
        0,
        15,
        0,
        0,
        'RECORDED_MANUAL',
        1,
        7,
        'No charge to customer; immediate reassignment and recorded for admin review after 15-minute wait.',
        '2026-01-01T00:00:00Z',
        'APPROVED',
        'Phase 2 binding default: technician no-show triggers reassignment and admin review'
    )
ON CONFLICT (id) DO NOTHING;

-- -----------------------------------------------------------------------------
-- 8. Dispatch & Operating Hours Policy (Dense Urban Mumbai Defaults)
-- -----------------------------------------------------------------------------
INSERT INTO dispatch_policy_configs (
    id, version, waves_json, max_radius_km, offer_window_seconds, batch_size,
    operating_start_local, operating_end_local, timezone, no_tech_fallback,
    effective_from, approval_status, change_reason
) VALUES (
    '80000000-0000-4000-8000-000000000001',
    1,
    '[{"wave":1,"minKm":0,"maxKm":1},{"wave":2,"minKm":1,"maxKm":2},{"wave":3,"minKm":2,"maxKm":3}]'::jsonb,
    5,
    15,
    3,
    TIME '09:00:00',
    TIME '21:00:00',
    'Asia/Kolkata',
    'SCHEDULE_OR_WAITLIST',
    '2026-01-01T00:00:00Z',
    'APPROVED',
    'Phase 0/2 binding dense-urban Mumbai dispatch and IST operating hours defaults'
) ON CONFLICT (id) DO NOTHING;

-- -----------------------------------------------------------------------------
-- 9. Warranty Policy (PLACEHOLDER — Needs Lawyer Review Before Launch)
-- -----------------------------------------------------------------------------
INSERT INTO warranty_policy_configs (
    id, service_id, version, duration_days, claim_window_days, covered_scope, exclusions,
    is_placeholder_text, effective_from, approval_status, change_reason
) VALUES (
    '90000000-0000-4000-8000-000000000001',
    NULL,
    1,
    7,
    7,
    'PLACEHOLDER (TEST MODE — PENDING LAWYER REVIEW): 7-day workmanship warranty covering defects in approved QuickFix labour.',
    'PLACEHOLDER (TEST MODE — PENDING LAWYER REVIEW): Excludes customer-supplied materials, pre-existing structural faults, and unapproved off-platform work.',
    TRUE,
    '2026-01-01T00:00:00Z',
    'APPROVED',
    'Phase 2 placeholder 7-day workmanship warranty default'
) ON CONFLICT (id) DO NOTHING;

-- -----------------------------------------------------------------------------
-- 10. Weekly Remittance Policy (PLACEHOLDER — Pending Company Bank/UPI GB-01)
-- -----------------------------------------------------------------------------
INSERT INTO weekly_remittance_policy_configs (
    id, version, cutoff_day, statement_day, due_day, grace_period_days,
    require_admin_review_before_pause, exclude_disputed_from_pause,
    official_upi_id_placeholder, official_bank_note, is_placeholder,
    effective_from, approval_status, change_reason
) VALUES (
    'a0000000-0000-4000-8000-000000000001',
    1,
    'SUNDAY',
    'MONDAY',
    'WEDNESDAY',
    3,
    TRUE,
    TRUE,
    'PLACEHOLDER-TEST-MODE@quickfix',
    'PLACEHOLDER (TEST MODE): Official QuickFix business bank account and UPI ID are NOT YET AVAILABLE (docs/go-live-blockers.md GB-01). Do not transfer real money.',
    TRUE,
    '2026-01-01T00:00:00Z',
    'APPROVED',
    'Phase 0/2 binding weekly cycle (Sun/Mon/Wed, 3-day grace, admin-reviewed undisputed pause)'
) ON CONFLICT (id) DO NOTHING;
