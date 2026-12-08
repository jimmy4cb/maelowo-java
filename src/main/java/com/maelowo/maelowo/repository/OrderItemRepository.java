package com.maelowo.maelowo.repository;

import com.maelowo.maelowo.dto.BestSellingProduct;
import com.maelowo.maelowo.entity.OrderItem;
import com.maelowo.maelowo.entity.OrderStatus;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.stereotype.Repository;

import java.util.List;

@Repository
public interface OrderItemRepository extends JpaRepository<OrderItem, Long> {

    @Query("""
            select new com.maelowo.maelowo.dto.BestSellingProduct(
                item.productName, item.productSku, sum(item.quantity), sum(item.unitPrice * item.quantity))
            from OrderItem item
            join item.order customerOrder
            where customerOrder.status = :status
            group by item.productName, item.productSku
            order by sum(item.quantity) desc, item.productName asc
            """)
    List<BestSellingProduct> findBestSellingProductsByOrderStatus(
            @Param("status") OrderStatus status,
            Pageable pageable);
}
