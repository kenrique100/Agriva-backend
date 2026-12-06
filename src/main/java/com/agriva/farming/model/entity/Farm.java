package com.agriva.farming.model.entity;

import com.agriva.shared.models.entity.AuditableEntity;
import jakarta.persistence.*;
import lombok.*;

import java.util.UUID;

@Entity
@Table(name = "farms")
@Data
@EqualsAndHashCode(callSuper = true)
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class Farm extends AuditableEntity {

    @Id
    @GeneratedValue(strategy = GenerationType.UUID)
    private UUID id;

    @Column(nullable = false, unique = true, length = 100)
    private String name;

    @Column(nullable = false, length = 50)
    @Builder.Default
    private String timezone = "Africa/Douala";

    @Column(name = "master_id")
    private UUID masterId;

    @Version
    @Column(nullable = false)
    private Long version;
}