package com.skr1l.backend.device;

import com.skr1l.backend.device.enums.DeviceStatus;
import com.skr1l.backend.shelf.Shelf;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.FetchType;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.OneToOne;
import jakarta.persistence.Table;
import lombok.AccessLevel;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;
import java.time.LocalDateTime;
import org.hibernate.annotations.TenantId;

@Entity
@Table(name = "devices")
@Getter
@Setter
@NoArgsConstructor
public class Device {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @TenantId
    @Setter(AccessLevel.NONE)
    @Column(name = "company_alias", nullable = false, updatable = false, length = 100)
    private String companyAlias;

    @Column(nullable = false, unique = true)
    private String deviceKey;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false)
    private DeviceStatus status;

    private LocalDateTime lastSeenAt;

    @OneToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "shelf_id", nullable = false, unique = true)
    private Shelf shelf;
}
