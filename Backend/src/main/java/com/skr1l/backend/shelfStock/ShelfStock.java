package com.skr1l.backend.shelfStock;

import jakarta.persistence.Column;
import com.skr1l.backend.shelfStock.enums.StockStatus;
import com.skr1l.backend.product.Product;
import com.skr1l.backend.shelf.Shelf;
import jakarta.persistence.*;
import lombok.AccessLevel;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;
import java.time.LocalDate;
import org.hibernate.annotations.TenantId;

@Entity
@Table(name = "shelf_stock")
@Getter
@Setter
@NoArgsConstructor
public class ShelfStock {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @TenantId
    @Setter(AccessLevel.NONE)
    @Column(name = "company_alias", nullable = false, updatable = false, length = 100)
    private String companyAlias;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "shelf_id", nullable = false)
    private Shelf shelf;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "product_id", nullable = false)
    private Product product;

    @Column(nullable = false)
    private Integer quantity;

    @Column(nullable = false)
    private LocalDate expirationDate;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false)
    private StockStatus status;
}