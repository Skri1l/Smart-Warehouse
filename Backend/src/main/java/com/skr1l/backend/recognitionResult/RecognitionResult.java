package com.skr1l.backend.recognitionResult;

import com.skr1l.backend.recognitionResult.enums.RecognitionStatus;
import com.skr1l.backend.imageEvent.ImageEvent;
import com.skr1l.backend.product.Product;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.FetchType;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.ManyToOne;
import jakarta.persistence.OneToOne;
import jakarta.persistence.Table;
import lombok.AccessLevel;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;
import org.hibernate.annotations.TenantId;

@Entity
@Table(name = "recognition_results")
@Getter
@Setter
@NoArgsConstructor
public class RecognitionResult {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @TenantId
    @Setter(AccessLevel.NONE)
    @Column(name = "company_alias", nullable = false, updatable = false, length = 100)
    private String companyAlias;

    @OneToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "image_event_id", nullable = false, unique = true)
    private ImageEvent imageEvent;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "product_id", nullable = false)
    private Product product;

    @Column(name = "detected_quantity")
    private Integer detectedQuantity;

    @Column(name = "quantity_delta")
    private Integer quantityDelta;

    @Column
    private Double confidence;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false)
    private RecognitionStatus status;
}
