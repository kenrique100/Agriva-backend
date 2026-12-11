package com.agriva.finance.model.entity;

import com.agriva.finance.model.enums.IncomeCategory;
import com.agriva.shared.models.entity.AuditableEntity;
import com.agriva.shared.models.enums.Currency;
import jakarta.persistence.*;
import lombok.*;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.UUID;

@Entity
@Table(name = "income")
@Getter
@Setter
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class Income extends AuditableEntity {

    @Id
    @GeneratedValue(strategy = GenerationType.UUID)
    private UUID id;

    @Column(name = "farm_id", nullable = false)
    private UUID farmId;

    @Column(name = "transaction_id")
    private UUID transactionId;

    @Column(name = "pond_id")
    private UUID pondId;

    @Column(name = "reason", nullable = false, length = 255)
    private String reason;

    @Column(name = "income_date", nullable = false)
    private LocalDate incomeDate;

    @Column(nullable = false)
    @Builder.Default
    private int quantity = 1;

    @Column(name = "amount_received", nullable = false, precision = 19, scale = 4)
    private BigDecimal amountReceived;

    @Column(name = "expected_amount", nullable = false, precision = 19, scale = 4)
    private BigDecimal expectedAmount;

    @Column(name = "due_balance", nullable = false, precision = 19, scale = 4)
    private BigDecimal dueBalance;

    @Column(length = 255)
    private String receipt;

    @Column(name = "created_by_user_id")
    private UUID createdByUserId;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 3)
    @Builder.Default
    private Currency currency = Currency.XAF;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 50)
    private IncomeCategory category;

    @Column(name = "source_type", length = 40)
    private String sourceType;

    @Column(name = "source_id")
    private UUID sourceId;

    @Column(name = "customer_name", length = 120)
    private String customerName;

    @Column(name = "unit_price", precision = 19, scale = 4)
    private BigDecimal unitPrice;

    @Column(name = "quantity_unit", length = 30)
    private String quantityUnit;

    @Column(name = "quantity_weight_kg", precision = 19, scale = 4)
    private BigDecimal quantityWeightKg;

    @Version
    @Column(nullable = false)
    private Long version;

    public void calculateDueBalance() {
        this.dueBalance = (expectedAmount != null && amountReceived != null)
                ? expectedAmount.subtract(amountReceived)
                : BigDecimal.ZERO;
    }

    public void markDeleted(LocalDateTime now) {
        setDeletedAt(now);
    }

    @Override
    public boolean equals(Object o) {
        if (this == o) return true;
        if (!(o instanceof Income other)) return false;
        return id != null && id.equals(other.id);
    }

    @Override
    public int hashCode() {
        return getClass().hashCode();
    }
}