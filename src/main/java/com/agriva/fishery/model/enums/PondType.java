package com.agriva.fishery.model.enums;

public enum PondType {

    EARTHEN(
            "Earthen",
            GrowthManagement.GOOD,
            InvestmentBand.LOW_MEDIUM,
            ManagementComplexity.MEDIUM,
            "Traditional pond dug into the soil. Lowest capex, relies on natural " +
                    "pond dynamics for aeration and waste processing."
    ),
    LINED_EARTHEN(
            "Lined earthen",
            GrowthManagement.GOOD,
            InvestmentBand.MEDIUM,
            ManagementComplexity.MEDIUM,
            "Earthen pond lined with HDPE or clay to reduce seepage and improve " +
                    "water retention."
    ),
    CONCRETE(
            "Concrete",
            GrowthManagement.GOOD,
            InvestmentBand.MEDIUM_HIGH,
            ManagementComplexity.MEDIUM,
            "Cast-concrete pond. Durable and easy to drain and disinfect; higher " +
                    "capex than earthen."
    ),
    TARPAULIN(
            "Tarpaulin",
            GrowthManagement.GOOD,
            InvestmentBand.LOW_MEDIUM,
            ManagementComplexity.MEDIUM_HIGH,
            "Liner-based pond on a lightweight frame. Portable and low capex, but " +
                    "requires careful water management."
    ),
    HDPE_TANK(
            "HDPE tank",
            GrowthManagement.GOOD,
            InvestmentBand.MEDIUM,
            ManagementComplexity.MEDIUM_HIGH,
            "Above-ground HDPE-lined tank. Easy to drain and clean; moderate capex."
    ),
    FIBREGLASS(
            "Fibreglass",
            GrowthManagement.GOOD,
            InvestmentBand.HIGH,
            ManagementComplexity.MEDIUM,
            "Pre-fabricated fibreglass tank. High capex, low maintenance — common " +
                    "for hatcheries and nurseries."
    ),
    BIOFLOC(
            "Biofloc",
            GrowthManagement.HIGH_PRODUCTION,
            InvestmentBand.HIGH,
            ManagementComplexity.VERY_HIGH,
            "Intensive recirculating system that grows microbial floc as feed. " +
                    "High yields, very demanding management."
    ),
    RAS(
            "RAS",
            GrowthManagement.HIGH_PRODUCTION,
            InvestmentBand.VERY_HIGH,
            ManagementComplexity.VERY_HIGH,
            "Recirculating aquaculture system with mechanical and biological " +
                    "filtration. Highest capex and operational complexity."
    ),
    RACEWAY(
            "Raceway",
            GrowthManagement.HIGH_PRODUCTION,
            InvestmentBand.HIGH,
            ManagementComplexity.HIGH,
            "Elongated flow-through raceway with continuous water exchange. High " +
                    "productivity; requires reliable water supply."
    ),
    CAGE_PEN(
            "Cage / pen",
            GrowthManagement.DEPENDS_ON_WATER_BODY,
            InvestmentBand.MEDIUM_HIGH,
            ManagementComplexity.HIGH,
            "Open-water cage or pen suspended in a lake, river, or reservoir. " +
                    "Productivity depends on the surrounding water body."
    );

    private final String displayName;
    private final GrowthManagement growthManagement;
    private final InvestmentBand investmentBand;
    private final ManagementComplexity managementComplexity;
    private final String description;

    PondType(String displayName,
             GrowthManagement growthManagement,
             InvestmentBand investmentBand,
             ManagementComplexity managementComplexity,
             String description) {
        this.displayName = displayName;
        this.growthManagement = growthManagement;
        this.investmentBand = investmentBand;
        this.managementComplexity = managementComplexity;
        this.description = description;
    }

    public String getDisplayName() {
        return displayName;
    }

    public GrowthManagement getGrowthManagement() {
        return growthManagement;
    }

    public InvestmentBand getInvestmentBand() {
        return investmentBand;
    }

    public ManagementComplexity getManagementComplexity() {
        return managementComplexity;
    }

    public String getDescription() {
        return description;
    }
}