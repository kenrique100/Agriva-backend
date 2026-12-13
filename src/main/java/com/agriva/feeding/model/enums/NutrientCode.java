package com.agriva.feeding.model.enums;

import lombok.Getter;

@Getter
public enum NutrientCode {
    CRUDE_PROTEIN("Crude protein", "%"),
    METABOLIZABLE_ENERGY("Metabolizable energy", "MJ/kg"),
    FAT("Fat", "%"),
    FIBRE("Fibre", "%"),
    CALCIUM("Calcium", "%"),
    TOTAL_PHOSPHORUS("Total phosphorus", "%"),
    AVAILABLE_PHOSPHORUS("Available phosphorus", "%"),
    LYSINE("Lysine", "%"),
    METHIONINE("Methionine", "%"),
    THREONINE("Threonine", "%"),
    SODIUM("Sodium", "%"),
    VITAMIN_C("Vitamin C", "mg/kg"),
    MOISTURE("Moisture", "%"),
    ASH("Ash", "%");

    private final String displayName;
    private final String unit;

    NutrientCode(String displayName, String unit) {
        this.displayName = displayName;
        this.unit = unit;
    }
}