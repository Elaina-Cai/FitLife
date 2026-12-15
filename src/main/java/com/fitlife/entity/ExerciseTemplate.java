package com.fitlife.entity;

/**
 * 运动推荐模板：推荐页的展示内容全部来自该表。
 */
public class ExerciseTemplate {

    private Long id;
    private String name;
    private String category;
    private Integer duration;
    private String description;
    private String imageName;
    private String goalMode;
    private Integer sortOrder;

    public ExerciseTemplate() {
    }

    public Long getId() {
        return id;
    }

    public void setId(Long id) {
        this.id = id;
    }

    public String getName() {
        return name;
    }

    public void setName(String name) {
        this.name = name;
    }

    public String getCategory() {
        return category;
    }

    public void setCategory(String category) {
        this.category = category;
    }

    public Integer getDuration() {
        return duration;
    }

    public void setDuration(Integer duration) {
        this.duration = duration;
    }

    public String getDescription() {
        return description;
    }

    public void setDescription(String description) {
        this.description = description;
    }

    public String getImageName() {
        return imageName;
    }

    public void setImageName(String imageName) {
        this.imageName = imageName;
    }

    public String getGoalMode() {
        return goalMode;
    }

    public void setGoalMode(String goalMode) {
        this.goalMode = goalMode;
    }

    public Integer getSortOrder() {
        return sortOrder;
    }

    public void setSortOrder(Integer sortOrder) {
        this.sortOrder = sortOrder;
    }
}
