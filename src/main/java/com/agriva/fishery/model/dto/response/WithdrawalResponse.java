package com.agriva.fishery.model.dto.response;

import com.fasterxml.jackson.annotation.JsonInclude;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.time.LocalDate;
import java.util.List;
import java.util.UUID;

/**
 * Active treatment withdrawals for a pond. A treatment is "active" when
 * <ol>
 *   <li>it is not voided, and</li>
 *   <li>{@code administered_at <= today < administered_at + withdrawal_days}.</li>
 * </ol>
 * {@code endsOn} is the earliest active end date (the date after which
 * harvest is first possible without overriding).
 */
@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
@JsonInclude(JsonInclude.Include.NON_NULL)
public class WithdrawalResponse {

    private UUID pondId;
    private LocalDate asOfDate;
    private boolean inWithdrawal;
    private LocalDate endsOn;
    private int activeCount;
    private List<TreatmentResponse> treatments;
}