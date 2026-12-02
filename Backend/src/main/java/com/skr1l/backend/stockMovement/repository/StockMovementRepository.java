package com.skr1l.backend.stockMovement.repository;

import com.skr1l.backend.stockMovement.StockMovement;
import com.skr1l.backend.stockMovement.enums.StockMovementSource;
import com.skr1l.backend.stockMovement.enums.StockMovementType;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.stereotype.Repository;
import java.time.LocalDateTime;
import java.util.Collection;
import java.util.List;

@Repository
public interface StockMovementRepository extends JpaRepository<StockMovement, Long> {

    List<StockMovement> findByProductId(Long productId);

    List<StockMovement> findByShelfId(Long shelfId);

    List<StockMovement> findByType(StockMovementType type);

    List<StockMovement> findBySource(StockMovementSource source);

    List<StockMovement> findByCreatedAtBetween(LocalDateTime from, LocalDateTime to);

    /**
     * Outgoing movements in {@code [from, to)} for the given SKUs, excluding the listed types.
     * The planner treats them as sales; camera updates arrive as ADJUSTMENT, so the sign is what matters.
     */
    @Query("""
        SELECT m FROM StockMovement m JOIN FETCH m.product p
        WHERE p.sku IN :skus
          AND m.quantityDelta < 0
          AND m.createdAt >= :from AND m.createdAt < :to
          AND m.type NOT IN :excludedTypes
        """)
    List<StockMovement> findOutflows(@Param("skus") Collection<String> skus,
                                     @Param("from") LocalDateTime from,
                                     @Param("to") LocalDateTime to,
                                     @Param("excludedTypes") Collection<StockMovementType> excludedTypes);
}
