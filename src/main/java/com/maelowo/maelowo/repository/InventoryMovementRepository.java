package com.maelowo.maelowo.repository;

import com.maelowo.maelowo.entity.InventoryMovement;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.stereotype.Repository;

import java.util.List;

@Repository
public interface InventoryMovementRepository extends JpaRepository<InventoryMovement, Long> {

    List<InventoryMovement> findTop50ByOrderByOccurredAtDesc();

    List<InventoryMovement> findAllByProduct_IdOrderByOccurredAtDesc(Long productId);

    @Modifying
    @Query("update InventoryMovement m set m.product = null where m.product.id = :productId")
    int detachProductReferences(@Param("productId") Long productId);
}
