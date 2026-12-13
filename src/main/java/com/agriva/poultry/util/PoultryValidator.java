package com.agriva.poultry.util;

import com.agriva.poultry.model.entity.PoultryBatch;
import com.agriva.poultry.model.entity.PoultryHouse;
import com.agriva.poultry.model.enums.PoultryBatchStatus;
import com.agriva.poultry.model.enums.PoultryProductionType;
import com.agriva.poultry.model.enums.PoultrySex;
import com.agriva.poultry.model.enums.PoultrySpecies;
import com.agriva.shared.exception.BusinessException;

public final class PoultryValidator {

    private PoultryValidator() {}

    public static String normalizeName(String raw) {
        if (raw == null || raw.isBlank()) {
            throw new BusinessException("Name must not be blank");
        }
        return raw.trim();
    }

    public static void assertCustomSpeciesNameForOther(PoultrySpecies species,
                                                       String customSpeciesName) {
        if (species == PoultrySpecies.OTHER
                && (customSpeciesName == null || customSpeciesName.isBlank())) {
            throw new BusinessException(
                    "A descriptive custom species name is required when species is OTHER");
        }
    }

    public static void assertHouseCapacity(PoultryHouse house,
                                           long newBatchPopulation,
                                           long currentActivePopulation) {
        if (house.getCapacity() == null) return;
        long projected = currentActivePopulation + newBatchPopulation;
        if (projected > house.getCapacity()) {
            throw new BusinessException(
                    "House capacity (" + house.getCapacity() + ") would be exceeded: "
                            + currentActivePopulation + " active birds + " + newBatchPopulation
                            + " new = " + projected);
        }
    }

    public static void assertBatchActive(PoultryBatch batch) {
        if (batch.getStatus() != PoultryBatchStatus.ACTIVE) {
            throw new BusinessException(
                    "Batch is not ACTIVE (status=" + batch.getStatus() + ")");
        }
    }

    public static void assertEggEligible(PoultryBatch batch) {
        assertBatchActive(batch);

        PoultryProductionType type = batch.getProductionType();
        boolean eggCapable = type == PoultryProductionType.EGG
                || type == PoultryProductionType.BREEDER
                || type == PoultryProductionType.DUAL_PURPOSE;
        if (!eggCapable) {
            throw new BusinessException(
                    "Egg production is only valid for EGG, BREEDER or DUAL_PURPOSE batches (productionType="
                            + type + ")");
        }
        if (batch.getSex() == PoultrySex.MALE) {
            throw new BusinessException(
                    "Egg production is not valid for a MALE-only batch");
        }
    }

    public static void assertPopulationAvailable(PoultryBatch batch, long quantity) {
        long current = batch.getCurrentCount() == null ? 0L : batch.getCurrentCount();
        if (current < quantity) {
            throw new com.agriva.shared.exception.InsufficientPoultryStockException(
                    batch.getBatchCode() != null ? batch.getBatchCode()
                            : batch.getId().toString(),
                    quantity, current);
        }
    }

    public static void assertEggCountsConsistent(Integer collected, Integer broken) {
        if (collected == null || collected < 0) {
            throw new BusinessException("eggsCollected must be >= 0");
        }
        int b = broken == null ? 0 : broken;
        if (b < 0) {
            throw new BusinessException("brokenEggs must be >= 0");
        }
        if (b > collected) {
            throw new BusinessException(
                    "brokenEggs (" + b + ") cannot exceed eggsCollected (" + collected + ")");
        }
    }
}