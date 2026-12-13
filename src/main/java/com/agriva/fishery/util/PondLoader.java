package com.agriva.fishery.util;

import com.agriva.fishery.model.entity.Pond;
import com.agriva.fishery.repository.PondRepository;
import com.agriva.shared.exception.InactivePondException;
import com.agriva.shared.exception.PondNotFoundException;

import java.util.UUID;

public final class PondLoader {

    private PondLoader() {}

    public static Pond load(PondRepository repository, UUID id, UUID farmId) {
        return repository.findByIdAndFarmIdLive(id, farmId)
                .orElseThrow(() -> new PondNotFoundException("Pond not found with ID: " + id));
    }

    public static Pond loadActive(PondRepository repository, UUID id, UUID farmId) {
        Pond pond = load(repository, id, farmId);
        if (!pond.isActive()) {
            throw new InactivePondException(pond.getName());
        }
        return pond;
    }
}