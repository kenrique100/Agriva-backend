package com.agriva.feeding.catalog;

import com.agriva.feeding.port.ConsumerType;
import lombok.Getter;

import java.util.Arrays;
import java.util.List;
import java.util.Optional;

@Getter
public enum TargetSpeciesCatalog {

    // Fishery
    TILAPIA("Tilapia", ConsumerType.FISHERY),
    CATFISH("Catfish", ConsumerType.FISHERY),
    CARP("Carp", ConsumerType.FISHERY),
    TROUT("Trout", ConsumerType.FISHERY),
    SEABASS("Seabass", ConsumerType.FISHERY),
    SALMON("Salmon", ConsumerType.FISHERY),

    // Poultry
    BROILER("Broiler", ConsumerType.POULTRY),
    LAYER("Layer", ConsumerType.POULTRY),
    TURKEY("Turkey", ConsumerType.POULTRY),
    DUCK("Duck", ConsumerType.POULTRY),
    QUAIL("Quail", ConsumerType.POULTRY),
    CHICKEN("Chicken", ConsumerType.POULTRY),

    OTHER("Other", null);

    private final String displayName;
    private final ConsumerType consumerType;

    TargetSpeciesCatalog(String displayName, ConsumerType consumerType) {
        this.displayName = displayName;
        this.consumerType = consumerType;
    }

    public static List<TargetSpeciesCatalog> forConsumerType(ConsumerType type) {
        return Arrays.stream(values())
                .filter(s -> s.consumerType == type)
                .toList();
    }

    public static Optional<TargetSpeciesCatalog> findByName(String name) {
        if (name == null || name.isBlank()) return Optional.empty();
        String n = name.trim().toLowerCase();
        return Arrays.stream(values())
                .filter(s -> s.name().toLowerCase().equals(n)
                        || s.displayName.toLowerCase().equals(n))
                .findFirst();
    }
}