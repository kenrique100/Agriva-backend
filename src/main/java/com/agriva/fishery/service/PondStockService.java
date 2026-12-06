package com.agriva.fishery.service;

import com.agriva.fishery.model.dto.request.AdjustStockRequest;
import com.agriva.fishery.model.dto.request.HarvestRequest;
import com.agriva.fishery.model.dto.request.PondStockRequest;
import com.agriva.fishery.model.dto.request.TransferRequest;
import com.agriva.fishery.model.dto.request.UpdateStockEntryRequest;
import com.agriva.fishery.model.dto.response.HarvestResponse;
import com.agriva.fishery.model.dto.response.TransferResponse;
import com.agriva.fishery.model.entity.Harvest;
import com.agriva.fishery.model.entity.Pond;
import com.agriva.fishery.model.entity.PondStock;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;

import java.io.PrintWriter;
import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.UUID;

public interface PondStockService {

    StockUpsertResult addStock(UUID pondId, PondStockRequest request, UUID farmId, UUID userId);

    PondStock decrementForMortality(Pond pond, String species, long quantity,
                                    LocalDate occurredOn, String reason,
                                    UUID userId, UUID mortalityRecordId);

    void applyGrowthSampleIfNewer(Pond pond, String species,
                                  BigDecimal averageWeightG, LocalDate sampledAt);

    Harvest harvest(UUID pondId, HarvestRequest request, UUID farmId, UUID userId);

    TransferResponse transfer(UUID fromPondId, TransferRequest request, UUID farmId, UUID userId);

    PondStock adjust(UUID pondId, AdjustStockRequest request, UUID farmId, UUID userId);

    PondStock updateStockEntry(UUID pondId, UUID stockId, UpdateStockEntryRequest request,
                               UUID farmId, UUID userId);

    PondStock restoreForMortalityVoid(Pond pond, String species, long quantity,
                                      LocalDate occurredOn, String reason,
                                      UUID userId, UUID mortalityRecordId);

    Page<HarvestResponse> listHarvestsForPond(UUID farmId, UUID pondId, Pageable pageable);

    void exportHarvestsToCsv(UUID farmId, PrintWriter writer, LocalDate from, LocalDate to);
}