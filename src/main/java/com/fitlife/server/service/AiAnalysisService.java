package com.fitlife.server.service;

import com.fitlife.dao.FoodDAO;
import com.fitlife.entity.AiConfig;
import com.fitlife.entity.BodyMetric;
import com.fitlife.entity.DailyNutritionSummary;
import com.fitlife.entity.DietRecord;
import com.fitlife.entity.ExerciseRecord;
import com.fitlife.entity.FitnessGoal;
import com.fitlife.entity.Food;
import com.fitlife.entity.User;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.sql.SQLException;
import java.time.LocalDate;
import java.time.format.DateTimeFormatter;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import java.util.function.Consumer;

/**
 * AI 分析服务：把用户的真实数据（资料、目标、今日饮食/运动、体重趋势）整理成快照，
 * 组装提示词并调用用户配置的模型生成建议。
 */
public class AiAnalysisService {

    public static final String TYPE_ALL = "综合评估";
    public static final String TYPE_DIET = "饮食优化";
    public static final String TYPE_EXERCISE = "运动计划";
    public static final List<String> ANALYSIS_TYPES =
            Arrays.asList(TYPE_ALL, TYPE_DIET, TYPE_EXERCISE);

    private final UserService userService = new UserService();
    private final BodyMetricService bodyMetricService = new BodyMetricService();
    private final DietService dietService = new DietService();
    private final ExerciseService exerciseService = new ExerciseService();
    private final FitnessGoalService goalService = new FitnessGoalService();
    private final FoodDAO foodDAO = new FoodDAO();
    private final AiConfigService aiConfigService = new AiConfigService();
    private final AiService aiService = new AiService();
    private final AiHistoryService aiHistoryService = new AiHistoryService();

    // 把用户数据整理成给模型（和页面预览）看的文字快照
    public String buildDataSummary(Long userId) throws SQLException {

        if (userId == null || userId <= 0) {
            throw new IllegalArgumentException("用户 ID 不合法！");
        }

        StringBuilder sb = new StringBuilder();
        LocalDate today = LocalDate.now();
        DateTimeFormatter dateFormatter = DateTimeFormatter.ofPattern("M/d");

        // 用户资料与当前体重
        User user = userService.getById(userId);
        BodyMetric latest = bodyMetricService.getLatest(userId);
        BigDecimal weight = latest != null && latest.getWeight() != null
                ? latest.getWeight() : (user == null ? null : user.getWeight());
        BigDecimal bodyFat = latest == null ? null : latest.getBodyFat();

        sb.append("【用户资料】\n");
        if (user == null) {
            sb.append("- 暂无用户资料\n");
        } else {
            sb.append("- 昵称：").append(user.getNickname() == null ? "未填写" : user.getNickname()).append("\n");
            sb.append("- 性别：").append(user.getGender() == null ? "未填写" : user.getGender())
                    .append("，年龄：").append(user.getAge() == null ? "未填写" : user.getAge() + " 岁")
                    .append("，身高：").append(user.getHeight() == null ? "未填写" : strip(user.getHeight()) + " cm")
                    .append("\n");
        }
        if (weight == null) {
            sb.append("- 当前体重：未填写\n");
        } else {
            sb.append("- 当前体重：").append(strip(weight)).append(" kg");
            if (user != null && user.getHeight() != null && user.getHeight().doubleValue() > 0) {
                double heightM = user.getHeight().doubleValue() / 100.0;
                double bmi = weight.doubleValue() / (heightM * heightM);
                sb.append("，BMI：").append(String.format("%.1f", bmi));
            }
            if (bodyFat != null) {
                sb.append("，体脂率：").append(strip(bodyFat)).append("%");
            }
            sb.append("\n");
        }

        // 健身目标
        FitnessGoal goal = goalService.getGoal(userId);
        sb.append("【健身目标】\n");
        if (goal == null) {
            sb.append("- 尚未设置健身目标\n");
        } else {
            sb.append("- 目标名称：").append(goal.getGoalName() == null ? "未填写" : goal.getGoalName()).append("\n");
            sb.append("- 目标方向：").append(goal.getGoalType() == null ? "未设置" : goal.getGoalType());
            if (goal.getTargetWeight() != null) {
                sb.append("，目标体重：").append(strip(goal.getTargetWeight())).append(" kg");
                if (weight != null) {
                    BigDecimal gap = "增肌".equals(goal.getGoalType())
                            ? goal.getTargetWeight().subtract(weight)
                            : weight.subtract(goal.getTargetWeight());
                    if (gap.compareTo(BigDecimal.ZERO) > 0) {
                        sb.append("（距离目标还差 ")
                                .append(strip(gap.setScale(1, RoundingMode.HALF_UP)))
                                .append(" kg）");
                    } else {
                        sb.append("（已达成目标）");
                    }
                }
            }
            sb.append("\n");
            sb.append("- 周期：")
                    .append(goal.getStartDate() == null ? "未设置" : goal.getStartDate().toString())
                    .append(" ~ ")
                    .append(goal.getEndDate() == null ? "未设置" : goal.getEndDate().toString())
                    .append("\n");
            sb.append("- 每周运动目标：").append(goal.getWeeklyExerciseDays()).append(" 天")
                    .append("，每日运动目标：").append(goal.getDailyExerciseMinutes()).append(" 分钟\n");
            sb.append("- 每日营养目标：热量 ").append(strip(goal.getDailyCaloriesGoal())).append(" 千卡")
                    .append("，蛋白质 ").append(strip(goal.getDailyProteinGoal())).append(" g")
                    .append("，碳水 ").append(strip(goal.getDailyCarbohydrateGoal())).append(" g")
                    .append("，脂肪 ").append(strip(goal.getDailyFatGoal())).append(" g\n");
        }

        // 今日饮食
        BigDecimal intake = dietService.getDailyCalories(userId, today);
        DailyNutritionSummary summary = dietService.getDailySummary(userId, today);
        double intakeValue = intake == null ? 0 : intake.doubleValue();

        sb.append("【今日饮食（").append(today).append("）】\n");
        if (intakeValue <= 0) {
            sb.append("- 今天还没有饮食记录\n");
        } else {
            sb.append("- 摄入热量：").append(Math.round(intakeValue)).append(" 千卡");
            if (summary != null) {
                sb.append("，蛋白质 ").append(Math.round(summary.getTotalProtein().doubleValue())).append(" g")
                        .append("，碳水 ").append(Math.round(summary.getTotalCarbohydrate().doubleValue())).append(" g")
                        .append("，脂肪 ").append(Math.round(summary.getTotalFat().doubleValue())).append(" g");
            }
            sb.append("\n");
            List<DietRecord> dietRecords = dietService.getByDate(userId, today);
            if (dietRecords != null && !dietRecords.isEmpty()) {
                List<String> items = new ArrayList<>();
                for (DietRecord record : dietRecords) {
                    Food food = foodDAO.findById(record.getFoodId());
                    String foodName = food == null ? "食物" : food.getFoodName();
                    items.add((record.getMealType() == null ? "饮食" : record.getMealType())
                            + " " + foodName + " " + strip(record.getFoodWeight()) + "g"
                            + "(" + Math.round(record.getCalories().doubleValue()) + " 千卡)");
                }
                sb.append("- 明细：").append(String.join("；", items)).append("\n");
            }
        }

        // 今日运动
        int todayDuration = exerciseService.getDailyDuration(userId, today);
        BigDecimal todayExerciseCalories = exerciseService.getDailyCalories(userId, today);
        double burnValue = todayExerciseCalories == null ? 0 : todayExerciseCalories.doubleValue();

        sb.append("【今日运动（").append(today).append("）】\n");
        if (todayDuration <= 0) {
            sb.append("- 今天还没有运动记录\n");
        } else {
            sb.append("- 运动时长：").append(todayDuration).append(" 分钟");
            if (todayExerciseCalories != null) {
                sb.append("，消耗约 ").append(Math.round(burnValue)).append(" 千卡");
            }
            sb.append("\n");
            List<ExerciseRecord> exerciseRecords = exerciseService.getByDate(userId, today);
            if (exerciseRecords != null && !exerciseRecords.isEmpty()) {
                List<String> items = new ArrayList<>();
                for (ExerciseRecord record : exerciseRecords) {
                    String caloriesText = record.getCalories() == null
                            ? "消耗未知" : "消耗 " + Math.round(record.getCalories().doubleValue()) + " 千卡";
                    items.add(record.getExerciseName() + " " + record.getDuration() + " 分钟（" + caloriesText + "）");
                }
                sb.append("- 明细：").append(String.join("；", items)).append("\n");
            }
        }

        // 今日净热量
        sb.append("【今日净热量】\n");
        if (intakeValue <= 0 && todayDuration <= 0) {
            sb.append("- 暂无饮食与运动数据\n");
        } else {
            sb.append("- 净摄入 = 摄入 ").append(Math.round(intakeValue))
                    .append(" - 运动消耗 ").append(Math.round(burnValue))
                    .append(" = ").append(Math.round(intakeValue - burnValue)).append(" 千卡\n");
        }

        // 本周运动
        int weeklyCount = exerciseService.getWeeklyCount(userId, today);
        int weeklyDuration = exerciseService.getWeeklyDuration(userId, today);
        sb.append("【本周运动】\n");
        sb.append("- 运动天数：").append(weeklyCount).append(" 天，累计时长：").append(weeklyDuration).append(" 分钟\n");

        // 近 7 天体重记录
        List<BodyMetric> metricList = bodyMetricService.getRange(userId, today.minusDays(6), today);
        sb.append("【近 7 天体重记录】\n");
        if (metricList == null || metricList.isEmpty()) {
            sb.append("- 暂无体重记录\n");
        } else {
            for (BodyMetric metric : metricList) {
                if (metric.getWeight() == null) {
                    continue;
                }
                sb.append("- ").append(metric.getRecordDate().format(dateFormatter))
                        .append("：").append(strip(metric.getWeight())).append(" kg");
                if (metric.getBodyFat() != null) {
                    sb.append("，体脂率 ").append(strip(metric.getBodyFat())).append("%");
                }
                sb.append("\n");
            }
        }

        return sb.toString();
    }

    // 系统提示词：限定角色、输出语言、格式与安全边界
    public String buildSystemPrompt() {
        return "你是 FitLife 健康管理应用中的 AI 健康助手，擅长根据用户的健身目标、饮食记录和运动记录给出个性化、可执行的建议。"
                + "要求：1. 只基于用户提供的数据进行分析，数据缺失时直接说明，不要编造；"
                + "2. 使用简体中文，分点回答，条理清晰，总字数控制在 400 字以内；"
                + "3. 语气友善、鼓励为主；"
                + "4. 不做疾病诊断，不推荐药物或极端节食，如涉及健康风险请建议咨询医生或营养师。";
    }

    // 用户提示词：数据快照 + 具体分析任务
    public String buildUserPrompt(Long userId, String analysisType) throws SQLException {
        String type = analysisType == null || analysisType.trim().isEmpty()
                ? TYPE_ALL : analysisType.trim();

        String task;
        if (TYPE_DIET.equals(type)) {
            task = "请重点分析今日及近期的饮食摄入是否合理（热量、蛋白质、碳水、脂肪比例），结合目标给出具体的饮食调整建议。";
        } else if (TYPE_EXERCISE.equals(type)) {
            task = "请重点分析今日及本周的运动情况（时长、频次、消耗），结合目标给出接下来一周的运动安排建议。";
        } else {
            task = "请综合评估我的健身进展（体重变化、饮食与运动完成情况），指出目前做得好的地方和需要改进的地方，并给出接下来一周的具体行动建议。";
        }

        return "以下是我的 FitLife 数据：\n\n" + buildDataSummary(userId)
                + "\n请完成以下任务：" + task;
    }

    // 读取用户配置并调用模型生成分析结果
    public String analyze(Long userId, String analysisType) throws Exception {
        AiConfig config = aiConfigService.getConfig(userId);
        if (config == null || config.getBaseUrl() == null || config.getBaseUrl().trim().isEmpty()) {
            throw new IllegalArgumentException("请先在「AI 模型设置」中填写接口地址并选择模型！");
        }
        if (config.getModel() == null || config.getModel().trim().isEmpty()) {
            throw new IllegalArgumentException("请先在「AI 模型设置」中选择或填写模型名称！");
        }

        String userPrompt = buildUserPrompt(userId, analysisType);
        String content = aiService.chat(
                config.getBaseUrl(),
                config.getApiKey(),
                config.getModel(),
                buildSystemPrompt(),
                userPrompt
        );
        // 保存本次分析结果到历史记录（写入失败不影响结果返回）
        aiHistoryService.save(userId, analysisType, config.getModel(), content);
        return content;
    }

    /**
     * 流式分析：边生成边通过 onDelta 回调增量文本，返回完整内容并保存历史记录。
     * 如果服务端不支持流式参数，会自动回退到一次性请求，并把完整结果回调一次。
     */
    public String analyzeStream(Long userId, String analysisType, Consumer<String> onDelta) throws Exception {

        AiConfig config = aiConfigService.getConfig(userId);
        if (config == null || config.getBaseUrl() == null || config.getBaseUrl().trim().isEmpty()) {
            throw new IllegalArgumentException("请先在「AI 模型设置」中填写接口地址并选择模型！");
        }
        if (config.getModel() == null || config.getModel().trim().isEmpty()) {
            throw new IllegalArgumentException("请先在「AI 模型设置」中选择或填写模型名称！");
        }

        String userPrompt = buildUserPrompt(userId, analysisType);
        String content;
        try {
            content = aiService.chatStream(
                    config.getBaseUrl(),
                    config.getApiKey(),
                    config.getModel(),
                    buildSystemPrompt(),
                    userPrompt,
                    onDelta
            );
        } catch (java.io.IOException e) {
            String message = e.getMessage() == null ? "" : e.getMessage();
            boolean maybeUnsupported = message.contains("HTTP 400")
                    || message.contains("HTTP 404")
                    || message.contains("HTTP 405")
                    || message.contains("HTTP 422")
                    || message.contains("返回内容为空");
            if (!maybeUnsupported) {
                throw e;
            }
            // 个别接口不支持 stream 参数或返回非流式内容时回退到普通请求
            content = aiService.chat(
                    config.getBaseUrl(),
                    config.getApiKey(),
                    config.getModel(),
                    buildSystemPrompt(),
                    userPrompt
            );
            if (onDelta != null && content != null) {
                onDelta.accept(content);
            }
        }

        // 保存本次分析结果到历史记录（写入失败不影响结果返回）
        aiHistoryService.save(userId, analysisType, config.getModel(), content);
        return content;
    }

    // 去掉小数末尾多余的 0，空值显示 --
    private String strip(BigDecimal value) {
        if (value == null) {
            return "--";
        }
        return value.stripTrailingZeros().toPlainString();
    }
}
