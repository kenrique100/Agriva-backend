package com.agriva.farming.controller;

import com.agriva.farming.model.dto.requests.CropRequest;
import com.agriva.farming.model.dto.response.CropBulkUploadResponse;
import com.agriva.farming.model.dto.response.CropResponse;
import com.agriva.farming.services.CropService;
import com.agriva.shared.security.AuthenticatedUser;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.multipart.MultipartFile;

import java.util.List;
import java.util.UUID;

@RestController
@RequestMapping("/api/v1/crops/catalog")
@RequiredArgsConstructor
public class CropController {

    private final CropService cropService;

    @GetMapping
    public ResponseEntity<List<CropResponse>> getAll(@AuthenticationPrincipal AuthenticatedUser u) {
        return ResponseEntity.ok(cropService.getCrops(u.farmId()));
    }

    @PostMapping
    @PreAuthorize("hasAnyRole('MASTER','ADMIN')")
    public ResponseEntity<CropResponse> create(
            @AuthenticationPrincipal AuthenticatedUser u,
            @Valid @RequestBody CropRequest req) {
        return ResponseEntity.status(HttpStatus.CREATED)
                .body(cropService.createCrop(req, u.farmId()));
    }

    @PutMapping("/{id}")
    @PreAuthorize("hasAnyRole('MASTER','ADMIN')")
    public ResponseEntity<CropResponse> update(
            @AuthenticationPrincipal AuthenticatedUser u,
            @PathVariable UUID id,
            @Valid @RequestBody CropRequest req) {
        return ResponseEntity.ok(cropService.updateCrop(id, req, u.farmId()));
    }

    @DeleteMapping("/{id}")
    @PreAuthorize("hasAnyRole('MASTER','ADMIN')")
    public ResponseEntity<Void> delete(
            @AuthenticationPrincipal AuthenticatedUser u,
            @PathVariable UUID id) {
        cropService.deleteCrop(id, u.farmId());
        return ResponseEntity.noContent().build();
    }

    @PostMapping(value = "/bulk", consumes = MediaType.MULTIPART_FORM_DATA_VALUE)
    @PreAuthorize("hasAnyRole('MASTER','ADMIN')")
    public ResponseEntity<CropBulkUploadResponse> bulkUpload(
            @AuthenticationPrincipal AuthenticatedUser u,
            @RequestPart("file") MultipartFile file) {
        return ResponseEntity.status(HttpStatus.CREATED)
                .body(cropService.bulkUploadCrops(file, u.farmId()));
    }
}