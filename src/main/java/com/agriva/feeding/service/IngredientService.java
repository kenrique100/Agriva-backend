package com.agriva.feeding.service;

import com.agriva.feeding.model.dto.request.AdjustIngredientStockRequest;
import com.agriva.feeding.model.dto.request.IngredientRequest;
import com.agriva.feeding.model.dto.request.IngredientStockReplenishRequest;
import com.agriva.feeding.model.dto.request.WriteOffIngredientStockRequest;
import com.agriva.feeding.model.dto.response.IngredientResponse;
import com.agriva.feeding.model.dto.response.IngredientStatsResponse;
import com.agriva.feeding.model.dto.response.IngredientStockAdjustmentResponse;
import com.agriva.shared.models.dto.BatchStatusResponse;
import com.agriva.shared.models.dto.BatchUploadResponse;
import com.agriva.shared.models.enums.Currency;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.web.multipart.MultipartFile;

import java.math.BigDecimal;
import java.util.List;
import java.util.UUID;

public interface IngredientService {

    IngredientResponse createIngredient(IngredientRequest request, UUID farmId, UUID userId);

    IngredientResponse createWithInitialStock(IngredientRequest request,
                                              BigDecimal initialQuantity,
                                              UUID farmId, UUID userId);

    Page<IngredientResponse> listIngredients(UUID farmId, Pageable pageable, Currency displayCurrency);

    List<UUID> listIngredientIds(UUID farmId);

    IngredientResponse getIngredient(UUID id, UUID farmId, Currency displayCurrency);

    IngredientResponse updateIngredient(UUID id, IngredientRequest request, UUID farmId, UUID userId, Currency displayCurrency);

    IngredientResponse replenishStock(UUID id, IngredientStockReplenishRequest request,
                                      UUID farmId, UUID userId, Currency displayCurrency);

    void softDelete(UUID id, UUID farmId);

    BatchUploadResponse bulkUpload(MultipartFile file, UUID farmId, UUID userId, String email);

    BatchStatusResponse bulkStatus(UUID batchId, UUID farmId);

    IngredientStatsResponse getStats(UUID farmId, Currency displayCurrency);

    IngredientResponse adjustStock(UUID id, AdjustIngredientStockRequest request,
                                   UUID farmId, UUID userId, Currency displayCurrency);

    IngredientResponse writeOffStock(UUID id, WriteOffIngredientStockRequest request,
                                     UUID farmId, UUID userId, Currency displayCurrency);

    Page<IngredientStockAdjustmentResponse> listStockAdjustments(UUID id, UUID farmId, Pageable pageable);

    // ---------- Backward-compatible overloads ----------

    default Page<IngredientResponse> listIngredients(UUID farmId, Pageable pageable) {
        return listIngredients(farmId, pageable, null);
    }

    default IngredientResponse getIngredient(UUID id, UUID farmId) {
        return getIngredient(id, farmId, null);
    }

    default IngredientResponse replenishStock(UUID id, IngredientStockReplenishRequest request,
                                              UUID farmId, UUID userId) {
        return replenishStock(id, request, farmId, userId, null);
    }

    default IngredientStatsResponse getStats(UUID farmId) {
        return getStats(farmId, null);
    }

    default IngredientResponse adjustStock(UUID id, AdjustIngredientStockRequest request,
                                           UUID farmId, UUID userId) {
        return adjustStock(id, request, farmId, userId, null);
    }

    default IngredientResponse writeOffStock(UUID id, WriteOffIngredientStockRequest request,
                                             UUID farmId, UUID userId) {
        return writeOffStock(id, request, farmId, userId, null);
    }
}