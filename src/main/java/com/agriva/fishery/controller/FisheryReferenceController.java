package com.agriva.fishery.controller;

import com.agriva.fishery.model.dto.response.FisheryReferenceResponse;
import com.agriva.fishery.model.dto.response.PondTypeInfoResponse;
import com.agriva.fishery.model.enums.PondType;
import lombok.RequiredArgsConstructor;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.util.Arrays;
import java.util.List;

@RestController
@RequestMapping("/api/v1/fishery/reference")
@RequiredArgsConstructor
@ConditionalOnProperty(name = "agriva.fishery.enabled",
        havingValue = "true", matchIfMissing = true)
public class FisheryReferenceController {

    @GetMapping
    public ResponseEntity<FisheryReferenceResponse> reference() {
        List<PondTypeInfoResponse> pondTypes = Arrays.stream(PondType.values())
                .map(PondTypeInfoResponse::from)
                .toList();

        return ResponseEntity.ok(FisheryReferenceResponse.builder()
                .pondTypes(pondTypes)
                .build());
    }
}