package com.agriva.feeding.port;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.Optional;
import java.util.UUID;

public interface FisheryCohortPort {

    Optional<CohortSnapshot> pondCohort(UUID farmId, UUID pondId);

    record CohortSnapshot(
            UUID pondId,
            String pondName,
            long headcount,
            BigDecimal averageWeightGrams,
            String dominantSpecies,
            LocalDate stockedAt
    ) {}
}