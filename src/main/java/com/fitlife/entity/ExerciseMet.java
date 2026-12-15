package com.fitlife.entity;

import java.math.BigDecimal;

/**
 * 运动 MET 系数（代谢当量），用于按公式估算运动消耗。
 * 来源：Compendium of Physical Activities。
 */
public class ExerciseMet {

    private Long id;
    private String name;
    private String category;
    private BigDecimal met;

    public ExerciseMet() {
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

    public BigDecimal getMet() {
        return met;
    }

    public void setMet(BigDecimal met) {
        this.met = met;
    }
}
