package com.agriva.feeding.catalog;

import lombok.Getter;

import java.util.Arrays;
import java.util.Optional;

@Getter
public enum FarmingIngredientCatalog {

    // Cereals & grains
    MAIZE("Maize", "Energy", 8.0),
    CORN("Corn", "Energy", 8.0),
    WHEAT("Wheat", "Energy", 11.0),
    WHEAT_BRAN("Wheat Bran", "Energy", 15.0),
    MAIZE_BRAN("Maize Bran", "Energy", 10.0),
    RICE("Rice", "Energy", 7.0),
    RICE_BRAN("Rice Bran", "Energy", 12.0),
    BARLEY("Barley", "Energy", 10.0),
    OATS("Oats", "Energy", 11.0),
    MILLET("Millet", "Energy", 11.0),
    SORGHUM("Sorghum", "Energy", 9.0),

    // Protein sources
    SOYA_BEANS("Soya Beans", "Protein", 36.0),
    SOYBEAN_MEAL("Soybean Meal", "Protein", 44.0),
    GROUNDNUT_MEAL("Groundnut Meal", "Protein", 47.0),
    COTTONSEED_MEAL("Cottonseed Meal", "Protein", 40.0),
    SUNFLOWER_MEAL("Sunflower Meal", "Protein", 28.0),
    CANOLA_MEAL("Canola Meal", "Protein", 36.0),
    SESAME_MEAL("Sesame Meal", "Protein", 42.0),
    FISH_MEAL("Fish Meal", "Protein", 60.0),
    BLOOD_MEAL("Blood Meal", "Protein", 80.0),
    MEAT_MEAL("Meat Meal", "Protein", 55.0),
    FEATHER_MEAL("Feather Meal", "Protein", 85.0),
    SHRIMP_MEAL("Shrimp Meal", "Protein", 40.0),
    INSECT_MEAL("Insect Meal", "Protein", 60.0),

    // Legumes
    COWPEA("Cowpea", "Protein", 24.0),
    GROUNDNUT("Groundnut", "Protein", 25.0),
    BEAN("Bean", "Protein", 22.0),

    // Tubers
    CASSAVA("Cassava", "Energy", 2.0),
    CASSAVA_CHIPS("Cassava Chips", "Energy", 2.0),
    CASSAVA_MEAL("Cassava Meal", "Energy", 2.5),
    SWEET_POTATO("Sweet Potato", "Energy", 5.0),

    // Oils & fats
    PALM_OIL("Palm Oil", "Energy", 0.0),
    PALM_KERNEL_MEAL("Palm Kernel Meal", "Energy", 16.0),
    VEGETABLE_OIL("Vegetable Oil", "Energy", 0.0),
    MOLASSES("Molasses", "Energy", 3.0),

    // Minerals
    DIPHOSPHATE_CALCIUM("Diphosphate Calcium", "Mineral", 0.0),
    DICALCIUM_PHOSPHATE("Dicalcium Phosphate", "Mineral", 0.0),
    MONOCALCIUM_PHOSPHATE("Monocalcium Phosphate", "Mineral", 0.0),
    BONE_MEAL("Bone Meal", "Mineral", 12.0),
    MARINE_SHELL_FLOUR("Marine Shell Flour", "Mineral", 0.0),
    LIMESTONE("Limestone", "Mineral", 0.0),
    SALT("Salt", "Mineral", 0.0),
    OYSTER_SHELL("Oyster Shell", "Mineral", 0.0),
    MAGNESIUM_OXIDE("Magnesium Oxide", "Mineral", 0.0),

    // Additives
    PREMIX("Premix", "Additive", 0.0),
    VITAMIN_A("Vitamin A", "Additive", 0.0),
    VITAMIN_C("Vitamin C", "Additive", 0.0),
    VITAMIN_D3("Vitamin D3", "Additive", 0.0),
    VITAMIN_E("Vitamin E", "Additive", 0.0),
    ANTI_TOXIN("Anti-Toxin", "Additive", 0.0),
    MYCOTOXIN_BINDER("Mycotoxin Binder", "Additive", 0.0),
    PROBIOTIC("Probiotic", "Additive", 0.0),
    ENZYME("Enzyme", "Additive", 0.0),
    METHIONINE("DL-Methionine", "Additive", 0.0),
    LYSINE("L-Lysine", "Additive", 0.0),
    CHOLINE_CHLORIDE("Choline Chloride", "Additive", 0.0),

    // Forages
    ALFALFA("Alfalfa", "Forage", 18.0),
    LUCERNE("Lucerne", "Forage", 18.0),
    GRASS_HAY("Grass Hay", "Forage", 10.0),
    STRAW("Straw", "Forage", 4.0),
    SILAGE("Silage", "Forage", 8.0),

    // By-products
    BREWERS_GRAIN("Brewer's Grain", "Protein", 25.0),
    DISTILLERS_GRAIN("Distiller's Grain", "Protein", 28.0);

    private final String displayName;
    private final String category;
    private final double defaultCrudeProteinPct;

    FarmingIngredientCatalog(String displayName, String category, double defaultCrudeProteinPct) {
        this.displayName = displayName;
        this.category = category;
        this.defaultCrudeProteinPct = defaultCrudeProteinPct;
    }

    public static Optional<FarmingIngredientCatalog> findByName(String name) {
        if (name == null || name.isBlank()) return Optional.empty();
        String n = name.trim().toLowerCase();
        return Arrays.stream(values())
                .filter(v -> v.displayName.toLowerCase().equals(n)
                        || v.name().toLowerCase().equals(n))
                .findFirst();
    }

    public static boolean isKnown(String name) {
        return findByName(name).isPresent();
    }
}