package com.agriva.poultry.model.entity;

import com.agriva.poultry.model.enums.PopulationMovementType;
import jakarta.persistence.*;
import lombok.*;
import org.hibernate.annotations.CreationTimestamp;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.UUID;

@Entity
@Table(name = "poultry_population_movement")
@Getter
@Setter
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class PoultryPopulationMovement {

    @Id
    @GeneratedValue(strategy = GenerationType.UUID)
    private UUID id;

    @Column(name = "farm_id", nullable = false)
    private UUID farmId;

    @Column(name = "house_id", nullable = false)
    private UUID houseId;

    @Column(name = "batch_id", nullable = false)
    private UUID batchId;

    @Enumerated(EnumType.STRING)
    @Column(name = "movement_type", nullable = false, length = 30)
    private PopulationMovementType movementType;

    @Column(name = "quantity_delta", nullable = false)
    private Long quantityDelta;

    @Column(name = "occurred_on", nullable = false)
    private LocalDate occurredOn;

    @Column(length = 500)
    private String reason;

    @Column(name = "related_record_id")
    private UUID relatedRecordId;

    @Column(name = "reversal_of")
    private UUID reversalOf;

    @Column(name = "created_by_user_id")
    private UUID createdByUserId;

    @CreationTimestamp
    @Column(name = "created_at", updatable = false)
    private LocalDateTime createdAt;
}