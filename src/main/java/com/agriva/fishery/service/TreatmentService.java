package com.agriva.fishery.service;

import com.agriva.fishery.model.dto.request.TreatmentRequest;
import com.agriva.fishery.model.dto.request.VoidTreatmentRequest;
import com.agriva.fishery.model.dto.response.TreatmentResponse;
import com.agriva.fishery.model.dto.response.WithdrawalResponse;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;

import java.io.PrintWriter;
import java.time.LocalDate;
import java.util.UUID;

public interface TreatmentService {

    TreatmentResponse record(UUID pondId, TreatmentRequest request, UUID farmId, UUID userId);

    Page<TreatmentResponse> listForPond(UUID pondId, UUID farmId, Pageable pageable);

    @Deprecated
    void delete(UUID pondId, UUID treatmentId, UUID farmId);

    TreatmentResponse voidTreatment(UUID pondId, UUID treatmentId,
                                    VoidTreatmentRequest request, UUID farmId, UUID userId);

    WithdrawalResponse getActiveWithdrawals(UUID pondId, UUID farmId);

    LocalDate activeWithdrawalEndsOn(UUID farmId, UUID pondId, String species, LocalDate asOf);

    void exportToCsv(UUID farmId, PrintWriter writer, LocalDate from, LocalDate to);
}