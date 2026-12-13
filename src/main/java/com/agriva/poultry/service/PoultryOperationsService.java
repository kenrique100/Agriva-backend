package com.agriva.poultry.service;

import com.agriva.poultry.model.dto.request.EggRecordRequest;
import com.agriva.poultry.model.dto.request.MortalityRecordRequest;
import com.agriva.poultry.model.dto.request.WeightSampleRequest;
import com.agriva.poultry.model.dto.response.BatchFcrResponse;
import com.agriva.poultry.model.dto.response.EggRecordResponse;
import com.agriva.poultry.model.dto.response.MortalityRecordResponse;
import com.agriva.poultry.model.dto.response.WeightSampleResponse;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;

import java.util.UUID;

public interface PoultryOperationsService {

    MortalityRecordResponse recordMortality(UUID batchId, MortalityRecordRequest request,
                                            UUID farmId, UUID userId);

    Page<MortalityRecordResponse> listMortality(UUID batchId, UUID farmId, Pageable pageable);

    WeightSampleResponse recordWeightSample(UUID batchId, WeightSampleRequest request,
                                            UUID farmId, UUID userId);

    Page<WeightSampleResponse> listWeightSamples(UUID batchId, UUID farmId, Pageable pageable);

    EggRecordResponse recordEggProduction(UUID batchId, EggRecordRequest request,
                                          UUID farmId, UUID userId);

    Page<EggRecordResponse> listEggRecords(UUID batchId, UUID farmId, Pageable pageable);

    BatchFcrResponse computeFcr(UUID batchId, UUID farmId);
}