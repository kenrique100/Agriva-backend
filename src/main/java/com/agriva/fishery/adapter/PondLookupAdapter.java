package com.agriva.fishery.adapter;

import com.agriva.fishery.model.entity.Pond;
import com.agriva.fishery.repository.PondRepository;
import com.agriva.shared.port.PondLookupPort;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Component;

import java.util.UUID;

@Component
@RequiredArgsConstructor
public class PondLookupAdapter implements PondLookupPort {

    private final PondRepository pondRepository;

    @Override
    public String getPondName(UUID farmId, UUID pondId) {
        if (farmId == null || pondId == null) {
            return null;
        }
        return pondRepository.findByIdAndFarmIdLive(pondId, farmId)
                .map(Pond::getName)
                .orElse(null);
    }
}