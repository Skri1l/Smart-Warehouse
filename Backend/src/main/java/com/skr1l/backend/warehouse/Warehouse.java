package com.skr1l.backend.warehouse;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import jakarta.persistence.UniqueConstraint;
import lombok.AccessLevel;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;
import org.hibernate.annotations.TenantId;

@Entity
@Table(name = "warehouses", uniqueConstraints =
        {@UniqueConstraint(columnNames = {"company_alias", "name", "address"})})
@Getter
@Setter
@NoArgsConstructor
public class Warehouse {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @TenantId
    @Setter(AccessLevel.NONE)
    @Column(name = "company_alias", nullable = false, updatable = false, length = 100)
    private String companyAlias;

    @Column(nullable = false)
    private String name;

    private String address;
}
