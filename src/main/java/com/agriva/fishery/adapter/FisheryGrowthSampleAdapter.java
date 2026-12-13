package com.agriva.fishery.adapter;

import com.agriva.feeding.port.FisheryGrowthSamplePort;
import com.agriva.fishery.repository.GrowthSampleRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Component;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.Optional;
import java.util.UUID;

@Component
@RequiredArgsConstructor
public class FisheryGrowthSampleAdapter implements FisheryGrowthSamplePort {

    private final GrowthSampleRepository growthSampleRepository;

    @Override
    public Optional<BigDecimal> latestAverageWeightGrams(
            UUID farmId, UUID pondId, String species, LocalDate asOf) {
        return growthSampleRepository
                .findLatestAverageWeightAtOrBefore(pondId, species, asOf);
    }
}