package com.fitlife.controller;

import javafx.fxml.FXML;
import javafx.fxml.FXMLLoader;
import javafx.scene.Parent;
import javafx.scene.control.Button;
import javafx.scene.layout.StackPane;

import java.io.IOException;
import java.util.Arrays;
import java.util.List;

/**
 * 主框架控制器：负责侧边栏导航与页面切换。
 */
public class MainController {

    @FXML
    private StackPane contentArea;

    @FXML
    private Button navHome;

    @FXML
    private Button navDiet;

    @FXML
    private Button navExercise;

    @FXML
    private Button navGoal;

    @FXML
    private Button navStats;

    @FXML
    private Button navAi;

    @FXML
    private Button navFood;

    @FXML
    private Button navProfile;

    @FXML
    private Button navSettings;

    @FXML
    private Button navLogout;

    private List<Button> navButtons;

    private static MainController instance;

    // 首页搜索后带到食物管理页的关键字
    private static String pendingFoodKeyword;

    public static MainController getInstance() {
        return instance;
    }

    public void navigateToDiet() {
        showDiet();
    }

    public void navigateToFood() {
        showFood();
    }

    // 带搜索关键字跳转到食物管理页
    public void navigateToFood(String keyword) {
        pendingFoodKeyword = keyword;
        showFood();
    }

    // 取出并清空待搜索关键字
    public static String consumePendingFoodKeyword() {
        String keyword = pendingFoodKeyword;
        pendingFoodKeyword = null;
        return keyword;
    }

    public void navigateToExercise() {
        showExercise();
    }

    public void navigateToGoal() {
        showGoal();
    }

    public void navigateToStats() {
        showStats();
    }

    public void navigateToAi() {
        showAi();
    }

    public void navigateToProfile() {
        showProfile();
    }

    @FXML
    private void initialize() {
        instance = this;
        navButtons = Arrays.asList(
                navHome, navDiet, navExercise, navGoal,
                navStats, navAi, navFood, navProfile
        );
        showHome();
    }

    @FXML
    private void showHome() {
        switchPage("/com/fitlife/view/home-view.fxml", navHome);
    }

    @FXML
    private void showDiet() {
        switchPage("/com/fitlife/view/diet-view.fxml", navDiet);
    }

    @FXML
    private void showExercise() {
        switchPage("/com/fitlife/view/exercise-view.fxml", navExercise);
    }

    @FXML
    private void showGoal() {
        switchPage("/com/fitlife/view/goal-view.fxml", navGoal);
    }

    @FXML
    private void showStats() {
        switchPage("/com/fitlife/view/stats-view.fxml", navStats);
    }

    @FXML
    private void showAi() {
        switchPage("/com/fitlife/view/ai-view.fxml", navAi);
    }

    @FXML
    private void showFood() {
        switchPage("/com/fitlife/view/food-view.fxml", navFood);
    }

    @FXML
    private void showProfile() {
        switchPage("/com/fitlife/view/profile-view.fxml", navProfile);
    }

    // 侧边栏「设置」：打开设置对话框（修改密码 / 关于 / 退出登录）
    @FXML
    private void showSettings() {
        AccountDialogs.showSettingsDialog();
    }

    @FXML
    private void logout() {
        AccountDialogs.logout();
    }

    /**
     * 切换内容区域页面，并同步侧边栏激活状态。
     */
    private void switchPage(String fxmlPath, Button activeButton) {
        for (Button button : navButtons) {
            button.getStyleClass().remove("active");
        }
        if (!activeButton.getStyleClass().contains("active")) {
            activeButton.getStyleClass().add("active");
        }

        try {
            Parent page = FXMLLoader.load(
                    getClass().getResource(fxmlPath)
            );
            contentArea.getChildren().setAll(page);
        } catch (IOException e) {
            e.printStackTrace();
        }
    }
}
