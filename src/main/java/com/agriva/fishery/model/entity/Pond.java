package com.agriva.fishery.model.entity;

import com.agriva.fishery.model.enums.PondType;
import com.agriva.shared.models.entity.AuditableEntity;
import jakarta.persistence.*;
import lombok.*;

import java.math.BigDecimal;
import java.util.UUID;

@Entity
@Table(name = "ponds")
@Data
@EqualsAndHashCode(callSuper = true)
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class Pond extends AuditableEntity {

    @Id
    @GeneratedValue(strategy = GenerationType.UUID)
    private UUID id;

    @Column(name = "farm_id", nullable = false)
    private UUID farmId;

    @Column(nullable = false, length = 100)
    private String name;

    @Enumerated(EnumType.STRING)
    @Column(name = "pond_type", length = 30)
    private PondType pondType;

    @Column(length = 255)
    private String location;

    @Column(name = "surface_area_m2", precision = 12, scale = 2)
    private BigDecimal surfaceAreaM2;

    @Column(name = "depth_m", precision = 6, scale = 2)
    private BigDecimal depthM;

    @Column(name = "created_by_user_id")
    private UUID createdByUserId;

    @Column(nullable = false)
    @Builder.Default
    private boolean active = true;

    @Version
    @Column(nullable = false)
    private Long version;
}