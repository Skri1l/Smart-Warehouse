package com.skr1l.backend.shelfStock.repository;

import com.skr1l.backend.planning.ProductStockSummary;
import jakarta.persistence.LockModeType;
import org.springframework.data.jpa.repository.Lock;
import com.skr1l.backend.shelfStock.ShelfStock;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.stereotype.Repository;
import com.skr1l.backend.shelfStock.enums.StockStatus;
import java.time.LocalDate;
import java.util.Collection;
import java.util.List;

@Repository
public interface ShelfStockRepository extends JpaRepository<ShelfStock, Long> {

    List<ShelfStock> findByShelfId(Long shelfId);

    List<ShelfStock> findByProductId(Long productId);

    List<ShelfStock> findByExpirationDate(LocalDate expirationDate);

    List<ShelfStock> findByExpirationDateBefore(LocalDate date);

  @Lock(LockModeType.PESSIMISTIC_WRITE)
  List<ShelfStock> findAllByShelfId(Long shelfId);

  @Query(value = """
    SELECT p.sku AS productSku,
           COALESCE(SUM(s.quantity), 0) AS totalQuantity
    FROM products p
    LEFT JOIN shelf_stock s ON s.product_id = p.id AND s.company_alias = p.company_alias
    WHERE p.sku IN (:skus) AND p.company_alias = :companyAlias
    GROUP BY p.sku
    """, nativeQuery = true)
  List<ProductStockSummary> findStockTotalsBySkus(@Param("skus") List<String> skus,
                                                  @Param("companyAlias") String companyAlias);

  /** Stock batches the planner can still use: in stock and not marked expired. */
  @Query("""
    SELECT s FROM ShelfStock s JOIN FETCH s.product p
    WHERE p.sku IN :skus AND s.quantity > 0 AND s.status = :status
    """)
  List<ShelfStock> findPlanningBatches(@Param("skus") Collection<String> skus,
                                       @Param("status") StockStatus status);
}
