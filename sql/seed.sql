USE fitlife_db;

-- =========================================================
-- 1. 运动 MET 系数表（Compendium of Physical Activities）
--    具体项目按名称取 MET，未知项目按运动类型默认行取 MET
-- =========================================================

INSERT INTO exercise_met (name, category, met)
SELECT '慢跑', '有氧', 8.3 FROM DUAL
WHERE NOT EXISTS (SELECT 1 FROM exercise_met WHERE name = '慢跑');
INSERT INTO exercise_met (name, category, met)
SELECT '跑步', '有氧', 8.3 FROM DUAL
WHERE NOT EXISTS (SELECT 1 FROM exercise_met WHERE name = '跑步');
INSERT INTO exercise_met (name, category, met)
SELECT '快走', '有氧', 3.8 FROM DUAL
WHERE NOT EXISTS (SELECT 1 FROM exercise_met WHERE name = '快走');
INSERT INTO exercise_met (name, category, met)
SELECT '骑行', '有氧', 7.5 FROM DUAL
WHERE NOT EXISTS (SELECT 1 FROM exercise_met WHERE name = '骑行');
INSERT INTO exercise_met (name, category, met)
SELECT '游泳', '有氧', 7.0 FROM DUAL
WHERE NOT EXISTS (SELECT 1 FROM exercise_met WHERE name = '游泳');
INSERT INTO exercise_met (name, category, met)
SELECT '跳绳', '有氧', 11.0 FROM DUAL
WHERE NOT EXISTS (SELECT 1 FROM exercise_met WHERE name = '跳绳');
INSERT INTO exercise_met (name, category, met)
SELECT '有氧', '有氧', 6.0 FROM DUAL
WHERE NOT EXISTS (SELECT 1 FROM exercise_met WHERE name = '有氧');
INSERT INTO exercise_met (name, category, met)
SELECT '力量训练', '力量', 5.0 FROM DUAL
WHERE NOT EXISTS (SELECT 1 FROM exercise_met WHERE name = '力量训练');
INSERT INTO exercise_met (name, category, met)
SELECT '力量', '力量', 5.0 FROM DUAL
WHERE NOT EXISTS (SELECT 1 FROM exercise_met WHERE name = '力量');
INSERT INTO exercise_met (name, category, met)
SELECT '瑜伽', '瑜伽', 2.5 FROM DUAL
WHERE NOT EXISTS (SELECT 1 FROM exercise_met WHERE name = '瑜伽');
INSERT INTO exercise_met (name, category, met)
SELECT '瑜伽拉伸', '瑜伽', 2.5 FROM DUAL
WHERE NOT EXISTS (SELECT 1 FROM exercise_met WHERE name = '瑜伽拉伸');
INSERT INTO exercise_met (name, category, met)
SELECT '球类', '球类', 6.0 FROM DUAL
WHERE NOT EXISTS (SELECT 1 FROM exercise_met WHERE name = '球类');
INSERT INTO exercise_met (name, category, met)
SELECT '其他', '其他', 4.0 FROM DUAL
WHERE NOT EXISTS (SELECT 1 FROM exercise_met WHERE name = '其他');

-- =========================================================
-- 2. 运动推荐模板（推荐页内容入库，按名称去重）
-- =========================================================

INSERT INTO exercise_template (name, category, duration, description, image_name, goal_mode, sort_order)
SELECT '慢跑', '有氧', 30, '提升心肺耐力', 'exercise-run.png', '减脂', 1 FROM DUAL
WHERE NOT EXISTS (SELECT 1 FROM exercise_template WHERE name = '慢跑');
INSERT INTO exercise_template (name, category, duration, description, image_name, goal_mode, sort_order)
SELECT '力量训练', '力量', 45, '增强肌肉力量', 'exercise-strength.png', '增肌', 2 FROM DUAL
WHERE NOT EXISTS (SELECT 1 FROM exercise_template WHERE name = '力量训练');
INSERT INTO exercise_template (name, category, duration, description, image_name, goal_mode, sort_order)
SELECT '瑜伽拉伸', '瑜伽', 30, '放松身心提高柔韧', 'exercise-yoga.png', '维持', 3 FROM DUAL
WHERE NOT EXISTS (SELECT 1 FROM exercise_template WHERE name = '瑜伽拉伸');
INSERT INTO exercise_template (name, category, duration, description, image_name, goal_mode, sort_order)
SELECT '跳绳', '有氧', 15, '高效燃脂', 'exercise-run.png', '减脂', 4 FROM DUAL
WHERE NOT EXISTS (SELECT 1 FROM exercise_template WHERE name = '跳绳');

-- 兼容升级前已存在的模板行：补齐适用目标方向
UPDATE exercise_template SET goal_mode = '减脂' WHERE name IN ('慢跑', '跳绳');
UPDATE exercise_template SET goal_mode = '增肌' WHERE name = '力量训练';
UPDATE exercise_template SET goal_mode = '维持' WHERE name = '瑜伽拉伸';

-- =========================================================
-- 3. 食物基础数据（按食物名去重，可重复执行）
--    图片与计量单位来自表字段，不再按名称在代码里映射
-- =========================================================

INSERT INTO food (food_name, category, calories, protein, carbohydrate, fat, image_name, unit)
SELECT '鸡胸肉', '肉类', 165, 31.0, 0.0, 3.6, 'food-chicken.png', '100g' FROM DUAL
WHERE NOT EXISTS (SELECT 1 FROM food WHERE food_name = '鸡胸肉' AND user_id IS NULL);

INSERT INTO food (food_name, category, calories, protein, carbohydrate, fat, image_name, unit)
SELECT '鸡蛋', '蛋类', 144, 13.3, 2.8, 8.8, 'food-egg.png', '100g' FROM DUAL
WHERE NOT EXISTS (SELECT 1 FROM food WHERE food_name = '鸡蛋' AND user_id IS NULL);

INSERT INTO food (food_name, category, calories, protein, carbohydrate, fat, image_name, unit)
SELECT '西兰花', '蔬菜', 34, 2.8, 6.6, 0.4, 'food-broccoli.png', '100g' FROM DUAL
WHERE NOT EXISTS (SELECT 1 FROM food WHERE food_name = '西兰花' AND user_id IS NULL);

INSERT INTO food (food_name, category, calories, protein, carbohydrate, fat, image_name, unit)
SELECT '苹果', '水果', 52, 0.3, 13.8, 0.2, 'food-apple.png', '100g' FROM DUAL
WHERE NOT EXISTS (SELECT 1 FROM food WHERE food_name = '苹果' AND user_id IS NULL);

INSERT INTO food (food_name, category, calories, protein, carbohydrate, fat, image_name, unit)
SELECT '香蕉', '水果', 89, 1.1, 22.8, 0.3, 'food-banana.png', '100g' FROM DUAL
WHERE NOT EXISTS (SELECT 1 FROM food WHERE food_name = '香蕉' AND user_id IS NULL);

INSERT INTO food (food_name, category, calories, protein, carbohydrate, fat, image_name, unit)
SELECT '燕麦片', '主食', 389, 16.9, 66.3, 6.9, 'food-oatmeal.png', '100g' FROM DUAL
WHERE NOT EXISTS (SELECT 1 FROM food WHERE food_name = '燕麦片' AND user_id IS NULL);

INSERT INTO food (food_name, category, calories, protein, carbohydrate, fat, image_name, unit)
SELECT '牛奶', '饮品', 54, 3.0, 3.4, 3.2, 'food-milk.png', '100ml' FROM DUAL
WHERE NOT EXISTS (SELECT 1 FROM food WHERE food_name = '牛奶' AND user_id IS NULL);

INSERT INTO food (food_name, category, calories, protein, carbohydrate, fat, image_name, unit)
SELECT '三文鱼', '肉类', 208, 20.4, 0.0, 13.4, 'food-salmon.png', '100g' FROM DUAL
WHERE NOT EXISTS (SELECT 1 FROM food WHERE food_name = '三文鱼' AND user_id IS NULL);

-- 兼容升级前已存在的食物行：补齐图片与计量单位
UPDATE food SET image_name = 'food-chicken.png', unit = '100g' WHERE food_name = '鸡胸肉' AND user_id IS NULL AND image_name IS NULL;
UPDATE food SET image_name = 'food-egg.png', unit = '100g' WHERE food_name = '鸡蛋' AND user_id IS NULL AND image_name IS NULL;
UPDATE food SET image_name = 'food-broccoli.png', unit = '100g' WHERE food_name = '西兰花' AND user_id IS NULL AND image_name IS NULL;
UPDATE food SET image_name = 'food-apple.png', unit = '100g' WHERE food_name = '苹果' AND user_id IS NULL AND image_name IS NULL;
UPDATE food SET image_name = 'food-banana.png', unit = '100g' WHERE food_name = '香蕉' AND user_id IS NULL AND image_name IS NULL;
UPDATE food SET image_name = 'food-oatmeal.png', unit = '100g' WHERE food_name = '燕麦片' AND user_id IS NULL AND image_name IS NULL;
UPDATE food SET image_name = 'food-milk.png', unit = '100ml' WHERE food_name = '牛奶' AND user_id IS NULL AND image_name IS NULL;
UPDATE food SET image_name = 'food-salmon.png', unit = '100g' WHERE food_name = '三文鱼' AND user_id IS NULL AND image_name IS NULL;

-- =========================================================
-- 4. 演示用户资料（testuser 账号，密码 123456）
-- =========================================================

-- 确保演示账号存在：密码哈希为旧版无盐 SHA-256("123456")，登录成功后会自动升级为加盐哈希
INSERT INTO user (username, password_hash, nickname)
SELECT 'testuser', '8d969eef6ecad3c29a3a629280e686cf0c3f5d5a86aff3ca12020c923adc6c92', 'Elaina' FROM DUAL
WHERE NOT EXISTS (SELECT 1 FROM user WHERE username = 'testuser');

-- 修复早期初始化脚本留下的占位哈希，保证演示账号可以正常登录
UPDATE user
SET password_hash = '8d969eef6ecad3c29a3a629280e686cf0c3f5d5a86aff3ca12020c923adc6c92'
WHERE username = 'testuser' AND password_hash = 'test_hash';

UPDATE user
SET nickname = 'Elaina', height = 165, weight = 52.5, age = 20, gender = '女',
    avatar = 'avatar-elaina.png'
WHERE username = 'testuser';


-- =========================================================
-- 5. 最近 30 天的演示记录（先清理再写入，可重复执行）
--    说明：演示数据只写入 testuser 一个账号，其他用户/新注册用户的页面从 0 开始统计；
--    清理时也只删除 testuser 的最近 30 天记录，避免重跑脚本误删其他账号的真实记录
-- =========================================================

SET @today = CURDATE();
SET @weekMon = DATE_SUB(@today, INTERVAL WEEKDAY(@today) DAY);
SET @demoUserId = (SELECT id FROM user WHERE username = 'testuser');

DELETE FROM diet_record
WHERE user_id = @demoUserId
  AND record_date BETWEEN DATE_SUB(@today, INTERVAL 30 DAY) AND @today;

DELETE FROM exercise_record
WHERE user_id = @demoUserId
  AND exercise_date BETWEEN DATE_SUB(@today, INTERVAL 30 DAY) AND @today;

DELETE FROM body_metric
WHERE user_id = @demoUserId
  AND record_date BETWEEN DATE_SUB(@today, INTERVAL 30 DAY) AND @today;

-- 5.1 身体指标：最近 7 天的体重（kg）与体脂率（%）
INSERT INTO body_metric (user_id, record_date, weight, body_fat)
SELECT u.id, DATE_SUB(@today, INTERVAL m.d_off DAY), m.weight, m.body_fat
FROM user u
CROSS JOIN (
    SELECT 6 AS d_off, 53.8 AS weight, 24.6 AS body_fat
    UNION ALL SELECT 5, 53.4, 24.5
    UNION ALL SELECT 4, 53.1, 24.4
    UNION ALL SELECT 3, 52.9, 24.3
    UNION ALL SELECT 2, 52.8, 24.2
    UNION ALL SELECT 1, 52.6, 24.0
    UNION ALL SELECT 0, 52.5, 23.9
) m
WHERE u.username = 'testuser';

-- 5.2 今日饮食记录（按食物每 100g 营养换算，记录时间取真实时间点）
INSERT INTO diet_record
(user_id, food_id, meal_type, food_weight, calories, protein, carbohydrate, fat, record_date, record_time)
SELECT u.id, f.id, d.meal_type, d.food_weight,
       ROUND(f.calories * d.food_weight / 100, 1),
       ROUND(f.protein * d.food_weight / 100, 1),
       ROUND(f.carbohydrate * d.food_weight / 100, 1),
       ROUND(f.fat * d.food_weight / 100, 1),
       @today, d.record_time
FROM user u
CROSS JOIN (
    SELECT '燕麦片' AS food_name, '早餐' AS meal_type, 100 AS food_weight, '08:05:00' AS record_time
    UNION ALL SELECT '牛奶', '早餐', 250, '08:10:00'
    UNION ALL SELECT '鸡胸肉', '午餐', 200, '12:20:00'
    UNION ALL SELECT '西兰花', '午餐', 200, '12:25:00'
    UNION ALL SELECT '苹果', '加餐', 100, '15:30:00'
    UNION ALL SELECT '三文鱼', '晚餐', 150, '18:40:00'
) d
JOIN food f ON f.food_name = d.food_name AND f.user_id IS NULL
WHERE u.username = 'testuser';

-- 5.3 前两天饮食记录（方便切换日期查看）
INSERT INTO diet_record
(user_id, food_id, meal_type, food_weight, calories, protein, carbohydrate, fat, record_date, record_time)
SELECT u.id, f.id, d.meal_type, d.food_weight,
       ROUND(f.calories * d.food_weight / 100, 1),
       ROUND(f.protein * d.food_weight / 100, 1),
       ROUND(f.carbohydrate * d.food_weight / 100, 1),
       ROUND(f.fat * d.food_weight / 100, 1),
       DATE_SUB(@today, INTERVAL d.d_off DAY), d.record_time
FROM user u
CROSS JOIN (
    SELECT '燕麦片' AS food_name, '早餐' AS meal_type, 100 AS food_weight, 1 AS d_off, '08:10:00' AS record_time
    UNION ALL SELECT '鸡胸肉', '午餐', 150, 1, '12:15:00'
    UNION ALL SELECT '苹果', '加餐', 100, 1, '15:40:00'
    UNION ALL SELECT '燕麦片', '早餐', 100, 2, '08:00:00'
    UNION ALL SELECT '鸡胸肉', '午餐', 150, 2, '12:30:00'
    UNION ALL SELECT '苹果', '加餐', 100, 2, '16:00:00'
) d
JOIN food f ON f.food_name = d.food_name AND f.user_id IS NULL
WHERE u.username = 'testuser';

-- 5.4 运动记录：MET 与消耗按公式计算后作为快照写入
--     消耗(kcal) = MET × 3.5 × 体重(kg) ÷ 200 × 时长(分钟)
INSERT INTO exercise_record
(user_id, exercise_name, exercise_type, duration, met, calories, exercise_date)
SELECT u.id, e.exercise_name, e.exercise_type, e.duration, m.met,
       ROUND(m.met * 3.5 * COALESCE(u.weight, 52.5) / 200 * e.duration, 1),
       e.exercise_date
FROM user u
CROSS JOIN (
    SELECT '跑步' AS exercise_name, '有氧' AS exercise_type, 45 AS duration, @today AS exercise_date
    UNION ALL SELECT '力量训练', '力量', 60, @weekMon
    UNION ALL SELECT '跑步', '有氧', 40, DATE_SUB(@weekMon, INTERVAL 7 DAY)
    UNION ALL SELECT '瑜伽', '瑜伽', 30, DATE_SUB(@weekMon, INTERVAL 5 DAY)
    UNION ALL SELECT '力量训练', '力量', 50, DATE_SUB(@weekMon, INTERVAL 3 DAY)
    UNION ALL SELECT '跑步', '有氧', 35, DATE_SUB(@weekMon, INTERVAL 1 DAY)
) e
JOIN exercise_met m ON m.name = e.exercise_name
WHERE u.username = 'testuser';

-- 5.5 健身目标（每个用户一条）
INSERT INTO fitness_goal
(user_id, goal_name, start_date, end_date, goal_type, target_weight,
 weekly_exercise_days, daily_exercise_minutes,
 daily_calories_goal, daily_protein_goal, daily_carbohydrate_goal, daily_fat_goal)
SELECT u.id, '减脂塑形',
       DATE_SUB(@today, INTERVAL 60 DAY), DATE_ADD(@today, INTERVAL 30 DAY),
       '减脂', 50.00,
       4, 60, 2000, 100, 250, 60
FROM user u
WHERE u.username = 'testuser'
ON DUPLICATE KEY UPDATE
    goal_name = VALUES(goal_name),
    start_date = VALUES(start_date),
    end_date = VALUES(end_date),
    goal_type = VALUES(goal_type),
    target_weight = VALUES(target_weight),
    weekly_exercise_days = VALUES(weekly_exercise_days),
    daily_exercise_minutes = VALUES(daily_exercise_minutes),
    daily_calories_goal = VALUES(daily_calories_goal),
    daily_protein_goal = VALUES(daily_protein_goal),
    daily_carbohydrate_goal = VALUES(daily_carbohydrate_goal),
    daily_fat_goal = VALUES(daily_fat_goal);
