USE fitlife_db;

-- =========================================================
-- 1. 食物基础数据（按食物名去重，可重复执行）
-- =========================================================

INSERT INTO food (food_name, category, calories, protein, carbohydrate, fat)
SELECT '鸡胸肉', '肉类', 165, 31.0, 0.0, 3.6 FROM DUAL
WHERE NOT EXISTS (SELECT 1 FROM food WHERE food_name = '鸡胸肉');

INSERT INTO food (food_name, category, calories, protein, carbohydrate, fat)
SELECT '鸡蛋', '蛋类', 144, 13.3, 2.8, 8.8 FROM DUAL
WHERE NOT EXISTS (SELECT 1 FROM food WHERE food_name = '鸡蛋');

INSERT INTO food (food_name, category, calories, protein, carbohydrate, fat)
SELECT '西兰花', '蔬菜', 34, 2.8, 6.6, 0.4 FROM DUAL
WHERE NOT EXISTS (SELECT 1 FROM food WHERE food_name = '西兰花');

INSERT INTO food (food_name, category, calories, protein, carbohydrate, fat)
SELECT '苹果', '水果', 52, 0.3, 13.8, 0.2 FROM DUAL
WHERE NOT EXISTS (SELECT 1 FROM food WHERE food_name = '苹果');

INSERT INTO food (food_name, category, calories, protein, carbohydrate, fat)
SELECT '香蕉', '水果', 89, 1.1, 22.8, 0.3 FROM DUAL
WHERE NOT EXISTS (SELECT 1 FROM food WHERE food_name = '香蕉');

INSERT INTO food (food_name, category, calories, protein, carbohydrate, fat)
SELECT '燕麦片', '主食', 389, 16.9, 66.3, 6.9 FROM DUAL
WHERE NOT EXISTS (SELECT 1 FROM food WHERE food_name = '燕麦片');

INSERT INTO food (food_name, category, calories, protein, carbohydrate, fat)
SELECT '牛奶', '饮品', 54, 3.0, 3.4, 3.2 FROM DUAL
WHERE NOT EXISTS (SELECT 1 FROM food WHERE food_name = '牛奶');

INSERT INTO food (food_name, category, calories, protein, carbohydrate, fat)
SELECT '三文鱼', '肉类', 208, 20.4, 0.0, 13.4 FROM DUAL
WHERE NOT EXISTS (SELECT 1 FROM food WHERE food_name = '三文鱼');

-- =========================================================
-- 2. 演示用户资料（testuser 账号）
-- =========================================================

UPDATE user
SET nickname = 'Elaina', height = 165, weight = 52.5, age = 20, gender = '女'
WHERE username = 'testuser';

-- 其他已存在用户如果资料为空，补一份默认资料
UPDATE user
SET height = COALESCE(height, 165),
    weight = COALESCE(weight, 52.5),
    age = COALESCE(age, 20),
    gender = COALESCE(gender, '女')
WHERE height IS NULL OR weight IS NULL OR age IS NULL OR gender IS NULL;

-- =========================================================
-- 3. 最近 30 天的演示记录（先清理再写入，可重复执行）
--    说明：只为当前已存在的用户生成，新注册用户的页面从 0 开始统计
-- =========================================================

SET @today = CURDATE();
SET @weekMon = DATE_SUB(@today, INTERVAL WEEKDAY(@today) DAY);

DELETE FROM diet_record
WHERE record_date BETWEEN DATE_SUB(@today, INTERVAL 30 DAY) AND @today;

DELETE FROM exercise_record
WHERE exercise_date BETWEEN DATE_SUB(@today, INTERVAL 30 DAY) AND @today;

DELETE FROM body_metric
WHERE record_date BETWEEN DATE_SUB(@today, INTERVAL 30 DAY) AND @today;

-- 3.1 身体指标：最近 7 天的体重（kg）与体脂率（%）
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
) m;

-- 3.2 今日饮食记录（按食物每 100g 营养换算）
INSERT INTO diet_record
(user_id, food_id, meal_type, food_weight, calories, protein, carbohydrate, fat, record_date)
SELECT u.id, f.id, d.meal_type, d.food_weight,
       ROUND(f.calories * d.food_weight / 100, 1),
       ROUND(f.protein * d.food_weight / 100, 1),
       ROUND(f.carbohydrate * d.food_weight / 100, 1),
       ROUND(f.fat * d.food_weight / 100, 1),
       @today
FROM user u
CROSS JOIN (
    SELECT '燕麦片' AS food_name, '早餐' AS meal_type, 100 AS food_weight
    UNION ALL SELECT '牛奶', '早餐', 250
    UNION ALL SELECT '鸡胸肉', '午餐', 200
    UNION ALL SELECT '西兰花', '午餐', 200
    UNION ALL SELECT '苹果', '加餐', 100
    UNION ALL SELECT '三文鱼', '晚餐', 150
) d
JOIN food f ON f.food_name = d.food_name;

-- 3.3 前两天饮食记录（方便切换日期查看）
INSERT INTO diet_record
(user_id, food_id, meal_type, food_weight, calories, protein, carbohydrate, fat, record_date)
SELECT u.id, f.id, d.meal_type, d.food_weight,
       ROUND(f.calories * d.food_weight / 100, 1),
       ROUND(f.protein * d.food_weight / 100, 1),
       ROUND(f.carbohydrate * d.food_weight / 100, 1),
       ROUND(f.fat * d.food_weight / 100, 1),
       DATE_SUB(@today, INTERVAL d.d_off DAY)
FROM user u
CROSS JOIN (
    SELECT '燕麦片' AS food_name, '早餐' AS meal_type, 100 AS food_weight, 1 AS d_off
    UNION ALL SELECT '鸡胸肉', '午餐', 150, 1
    UNION ALL SELECT '苹果', '加餐', 100, 1
    UNION ALL SELECT '燕麦片', '早餐', 100, 2
    UNION ALL SELECT '鸡胸肉', '午餐', 150, 2
    UNION ALL SELECT '苹果', '加餐', 100, 2
) d
JOIN food f ON f.food_name = d.food_name;

-- 3.4 运动记录：今天、本周一，以及上周的几次训练
INSERT INTO exercise_record (user_id, exercise_name, exercise_type, duration, exercise_date)
SELECT u.id, e.exercise_name, e.exercise_type, e.duration, e.exercise_date
FROM user u
CROSS JOIN (
    SELECT '跑步' AS exercise_name, '有氧' AS exercise_type, 45 AS duration, @today AS exercise_date
    UNION ALL SELECT '力量训练', '力量', 60, @weekMon
    UNION ALL SELECT '跑步', '有氧', 40, DATE_SUB(@weekMon, INTERVAL 7 DAY)
    UNION ALL SELECT '瑜伽', '拉伸', 30, DATE_SUB(@weekMon, INTERVAL 5 DAY)
    UNION ALL SELECT '力量训练', '力量', 50, DATE_SUB(@weekMon, INTERVAL 3 DAY)
    UNION ALL SELECT '跑步', '有氧', 35, DATE_SUB(@weekMon, INTERVAL 1 DAY)
) e;

-- 3.5 健身目标（每个用户一条）
INSERT INTO fitness_goal
(user_id, goal_name, start_date, end_date, weekly_exercise_days, daily_exercise_minutes,
 daily_calories_goal, daily_protein_goal, daily_carbohydrate_goal, daily_fat_goal)
SELECT u.id, '减脂塑形',
       DATE_SUB(@today, INTERVAL 60 DAY), DATE_ADD(@today, INTERVAL 30 DAY),
       4, 60, 2000, 100, 250, 60
FROM user u
ON DUPLICATE KEY UPDATE
    goal_name = VALUES(goal_name),
    start_date = VALUES(start_date),
    end_date = VALUES(end_date),
    weekly_exercise_days = VALUES(weekly_exercise_days),
    daily_exercise_minutes = VALUES(daily_exercise_minutes),
    daily_calories_goal = VALUES(daily_calories_goal),
    daily_protein_goal = VALUES(daily_protein_goal),
    daily_carbohydrate_goal = VALUES(daily_carbohydrate_goal),
    daily_fat_goal = VALUES(daily_fat_goal);
