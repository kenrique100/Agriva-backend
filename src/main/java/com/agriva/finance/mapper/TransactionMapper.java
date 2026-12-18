package com.agriva.finance.mapper;

import com.agriva.finance.model.dto.response.TransactionResponse;
import com.agriva.finance.model.entity.Transaction;
import org.springframework.stereotype.Component;

import java.math.BigDecimal;

@Component
public class TransactionMapper {

    public TransactionResponse toResponse(Transaction tx, String createdByUsername, String createdByRole,
                                          BigDecimal totalAmount, String primaryType) {
        return TransactionResponse.builder()
                .id(tx.getId())
                .farmId(tx.getFarmId())
                .transactionRef(tx.getTransactionRef())
                .occurredAt(tx.getOccurredAt())
                .status(tx.getStatus().name())
                .notes(tx.getNotes())
                .createdByUserId(tx.getCreatedByUserId())
                .createdByUsername(createdByUsername)
                .createdByRole(createdByRole)
                .createdAt(tx.getCreatedAt())
                .updatedAt(tx.getUpdatedAt())
                .totalAmount(totalAmount)
                .primaryType(primaryType)
                .build();
    }
}