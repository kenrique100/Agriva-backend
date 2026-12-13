package com.agriva.feeding.port;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.Optional;
import java.util.UUID;

public interface FisheryGrowthSamplePort {

    Optional<BigDecimal> latestAverageWeightGrams(
            UUID farmId, UUID pondId, String species, LocalDate asOf);
}