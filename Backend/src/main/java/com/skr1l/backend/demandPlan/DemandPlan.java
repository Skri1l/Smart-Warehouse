package com.skr1l.backend.demandPlan;

import com.skr1l.backend.product.Product;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.FetchType;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.ManyToOne;
import jakarta.persistence.Table;
import lombok.AccessLevel;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;
import java.time.LocalDate;
import org.hibernate.annotations.TenantId;

@Entity
@Table(name = "demand_plans")
@Getter
@Setter
@NoArgsConstructor
public class DemandPlan {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @TenantId
    @Setter(AccessLevel.NONE)
    @Column(name = "company_alias", nullable = false, updatable = false, length = 100)
    private String companyAlias;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "product_id", nullable = false)
    private Product product;

    @Column(nullable = false)
    private LocalDate requiredDate;

    @Column(nullable = false)
    private Integer requiredQuantity;
}