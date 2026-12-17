package com.agriva.feeding.controller;

import com.agriva.feeding.catalog.FarmingIngredientCatalog;
import com.agriva.feeding.catalog.TargetSpeciesCatalog;
import com.agriva.feeding.port.ConsumerType;
import lombok.RequiredArgsConstructor;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

import java.util.Arrays;
import java.util.List;
import java.util.Map;

@RestController
@RequestMapping("/api/v1/feeding/catalog")
@RequiredArgsConstructor
@ConditionalOnProperty(name = "agriva.feeding.enabled",
        havingValue = "true", matchIfMissing = true)
public class FeedingCatalogController {

    @GetMapping("/ingredients")
    public ResponseEntity<List<Map<String, Object>>> ingredientCatalog() {
        List<Map<String, Object>> out = Arrays.stream(FarmingIngredientCatalog.values())
                .map(v -> Map.<String, Object>of(
                        "value", v.name(),
                        "displayName", v.getDisplayName(),
                        "category", v.getCategory(),
                        "defaultCrudeProteinPct", v.getDefaultCrudeProteinPct()))
                .toList();
        return ResponseEntity.ok(out);
    }

    @GetMapping("/species")
    public ResponseEntity<List<Map<String, Object>>> speciesCatalog(
            @RequestParam(required = false) ConsumerType consumerType) {

        List<TargetSpeciesCatalog> values = consumerType != null
                ? TargetSpeciesCatalog.forConsumerType(consumerType)
                : Arrays.asList(TargetSpeciesCatalog.values());

        List<Map<String, Object>> out = values.stream()
                .map(v -> Map.<String, Object>of(
                        "value", v.name(),
                        "displayName", v.getDisplayName(),
                        "consumerType", v.getConsumerType() == null
                                ? "OTHER" : v.getConsumerType().name()))
                .toList();
        return ResponseEntity.ok(out);
    }
}