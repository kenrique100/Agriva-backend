package com.agriva.feeding.model.entity;

import com.agriva.feeding.model.enums.IngredientUnit;
import jakarta.persistence.*;
import lombok.*;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.UUID;

@Entity
@Table(name = "ingredient_stock_lot")
@Getter
@Setter
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class IngredientStockLot {

    @Id
    @GeneratedValue(strategy = GenerationType.UUID)
    private UUID id;

    @Column(name = "farm_id", nullable = false)
    private UUID farmId;

    @Column(name = "ingredient_id", nullable = false)
    private UUID ingredientId;

    @Column(name = "lot_code", nullable = false, length = 100)
    private String lotCode;

    @Column(name = "quantity_on_hand", nullable = false, precision = 19, scale = 4)
    @Builder.Default
    private BigDecimal quantityOnHand = BigDecimal.ZERO;

    @Column(name = "quantity_reserved", nullable = false, precision = 19, scale = 4)
    @Builder.Default
    private BigDecimal quantityReserved = BigDecimal.ZERO;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 10)
    private IngredientUnit unit;

    @Column(name = "expiry_date")
    private LocalDate expiryDate;

    @Column(name = "storage_location", length = 120)
    private String storageLocation;

    @Column(name = "received_at")
    private LocalDateTime receivedAt;

    @Column(name = "supplier", length = 200)
    private String supplier;

    @Column(name = "unit_cost", precision = 19, scale = 4)
    private BigDecimal unitCost;

    @Column(name = "purchase_expense_id")
    private UUID purchaseExpenseId;

    @Column(name = "expense_booking_status", length = 20)
    private String expenseBookingStatus;

    @Version
    @Column(nullable = false)
    private Long version;
}