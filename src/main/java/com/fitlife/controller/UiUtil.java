package com.fitlife.controller;

import com.fitlife.service.AvatarService;
import com.fitlife.service.FoodImageService;
import javafx.application.Platform;
import javafx.beans.binding.Bindings;
import javafx.collections.ObservableList;
import javafx.scene.Node;
import javafx.scene.chart.PieChart;
import javafx.scene.control.DateCell;
import javafx.scene.control.DatePicker;
import javafx.scene.control.Dialog;
import javafx.scene.image.Image;
import javafx.scene.image.ImageView;
import javafx.scene.shape.Circle;
import javafx.scene.shape.Rectangle;

import java.nio.file.Files;
import java.nio.file.Path;
import java.time.LocalDate;

/**
 * 界面通用小工具：图片加载、圆角裁切与圆形裁切。
 */
public final class UiUtil {

    // 未设置头像或自定义头像文件丢失时使用的默认头像
    private static final String DEFAULT_AVATAR = "avatar-elaina.png";

    private UiUtil() {
    }

    /**
     * 给对话框应用主样式表。
     */
    public static void styleDialog(Dialog<?> dialog) {
        dialog.getDialogPane().getStylesheets().add(
                UiUtil.class.getResource("/com/fitlife/css/main.css").toExternalForm());
    }

    /**
     * 限制日期选择器不能选择今天之后的日期（饮食、运动记录不允许未来日期）。
     */
    public static void limitToToday(DatePicker picker) {
        picker.setDayCellFactory(dp -> new DateCell() {
            @Override
            public void updateItem(LocalDate item, boolean empty) {
                super.updateItem(item, empty);
                if (item != null && item.isAfter(LocalDate.now())) {
                    setDisable(true);
                    setStyle("-fx-background-color: #F1F5F2; -fx-text-fill: #B7C4BB;");
                }
            }
        });
    }

    public static Image loadImage(String fileName) {
        return new Image(UiUtil.class
                .getResourceAsStream("/com/fitlife/images/" + fileName));
    }

    /**
     * 头像文件名：user.avatar 为空时使用占位头像。
     */
    public static String avatarFile(String avatar) {
        if (avatar == null || avatar.trim().isEmpty()) {
            return DEFAULT_AVATAR;
        }
        return avatar.trim();
    }

    /**
     * 加载用户头像：user.avatar 为 "custom:文件名" 时从本机头像目录读取，
     * 否则按内置资源文件名加载；文件缺失或损坏时回退到默认头像。
     */
    public static Image loadAvatar(String avatar) {
        if (avatar != null && avatar.trim().startsWith(AvatarService.CUSTOM_PREFIX)) {
            // 自定义头像保存在服务端，本机缓存缺失时先下载
            AvatarService.ensureCached(avatar);
            Path file = AvatarService.resolveCustomFile(avatar);
            if (file != null && Files.isRegularFile(file)) {
                try {
                    Image image = new Image(file.toUri().toString(),
                            AvatarService.AVATAR_SIZE, AvatarService.AVATAR_SIZE, true, true);
                    if (!image.isError()) {
                        return image;
                    }
                } catch (Exception e) {
                    e.printStackTrace();
                }
            }
            return loadImage(DEFAULT_AVATAR);
        }
        Image image = loadImage(avatarFile(avatar));
        if (image == null || image.isError()) {
            image = loadImage(DEFAULT_AVATAR);
        }
        return image;
    }

    public static void setRounded(ImageView imageView, String fileName, double radius) {
        setRounded(imageView, loadImage(fileName), radius);
    }

    public static void setRounded(ImageView imageView, Image image, double radius) {
        imageView.setSmooth(true);
        imageView.setImage(image);
        Rectangle clip = new Rectangle();
        clip.setArcWidth(radius * 2);
        clip.setArcHeight(radius * 2);
        clip.widthProperty().bind(Bindings.createDoubleBinding(
                () -> imageView.getLayoutBounds().getWidth(),
                imageView.layoutBoundsProperty()));
        clip.heightProperty().bind(Bindings.createDoubleBinding(
                () -> imageView.getLayoutBounds().getHeight(),
                imageView.layoutBoundsProperty()));
        imageView.setClip(clip);
    }

    /**
     * 加载食物图片：image_name 为 "custom:文件名" 时从本机食物图片目录读取，
     * 否则按内置资源加载；文件缺失或加载失败返回 null（调用方显示占位图标）。
     */
    public static Image loadFoodImage(String imageName) {
        if (imageName == null || imageName.trim().isEmpty()) {
            return null;
        }
        if (FoodImageService.isCustom(imageName)) {
            // 自定义食物图片保存在服务端，本机缓存缺失时先下载
            FoodImageService.ensureCached(imageName);
            Path file = FoodImageService.resolveCustomFile(imageName);
            if (file != null && Files.isRegularFile(file)) {
                try {
                    Image image = new Image(file.toUri().toString());
                    if (!image.isError()) {
                        return image;
                    }
                } catch (Exception e) {
                    e.printStackTrace();
                }
            }
            return null;
        }
        Image image = loadImage(imageName.trim());
        return image == null || image.isError() ? null : image;
    }

    /**
     * 给饼图各切片显式上色：PieChart 重新 setData 后 default-color 索引会错位导致配色漂移，
     * 这里在数据渲染完成后直接给切片节点写入颜色。
     */
    public static void applyPieColors(PieChart chart, String... colors) {
        Platform.runLater(() -> {
            ObservableList<PieChart.Data> dataList = chart.getData();
            for (int i = 0; i < dataList.size() && i < colors.length; i++) {
                Node node = dataList.get(i).getNode();
                if (node != null) {
                    node.setStyle("-fx-pie-color: " + colors[i] + ";");
                }
            }
        });
    }

    public static void setCircle(ImageView imageView, String fileName) {
        setCircle(imageView, loadImage(fileName));
    }

    public static void setCircle(ImageView imageView, Image image) {
        imageView.setSmooth(true);
        imageView.setImage(image);
        Circle clip = new Circle();
        clip.centerXProperty().bind(Bindings.createDoubleBinding(
                () -> imageView.getLayoutBounds().getWidth() / 2,
                imageView.layoutBoundsProperty()));
        clip.centerYProperty().bind(Bindings.createDoubleBinding(
                () -> imageView.getLayoutBounds().getHeight() / 2,
                imageView.layoutBoundsProperty()));
        clip.radiusProperty().bind(Bindings.createDoubleBinding(
                () -> Math.min(imageView.getLayoutBounds().getWidth(),
                        imageView.getLayoutBounds().getHeight()) / 2,
                imageView.layoutBoundsProperty()));
        imageView.setClip(clip);
    }
}
