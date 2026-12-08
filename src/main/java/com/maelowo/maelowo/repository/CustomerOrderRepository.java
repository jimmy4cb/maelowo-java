package com.maelowo.maelowo.repository;

import com.maelowo.maelowo.entity.CustomerOrder;
import com.maelowo.maelowo.entity.OrderStatus;
import org.springframework.data.jpa.repository.EntityGraph;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.stereotype.Repository;

import java.math.BigDecimal;
import java.util.List;
import java.util.Optional;

@Repository
public interface CustomerOrderRepository extends JpaRepository<CustomerOrder, Long> {

    @EntityGraph(attributePaths = "customer")
    List<CustomerOrder> findAllByOrderByCreatedAtDesc();

    @EntityGraph(attributePaths = "customer")
    List<CustomerOrder> findAllByReferenceContainingIgnoreCaseOrderByCreatedAtDesc(String reference);

    @EntityGraph(attributePaths = "customer")
    List<CustomerOrder> findTop5ByOrderByCreatedAtDesc();

    @EntityGraph(attributePaths = {"customer", "items"})
    Optional<CustomerOrder> findByReferenceIgnoreCase(String reference);

    List<CustomerOrder> findAllByCustomer_IdOrderByCreatedAtDesc(Long customerId);

    List<CustomerOrder> findTop50ByCustomerAccount_IdOrderByCreatedAtDesc(Long accountId);

    @EntityGraph(attributePaths = "items")
    List<CustomerOrder> findAllByIdIn(List<Long> ids);

    long countByStatus(OrderStatus status);

    @Query("select coalesce(sum(o.totalAmount), 0) from CustomerOrder o where o.status = :status")
    BigDecimal sumTotalAmountByStatus(@Param("status") OrderStatus status);

    @Query("""
            select distinct o from CustomerOrder o
            join fetch o.customer
            left join fetch o.items
            where o.id = :id
            """)
    Optional<CustomerOrder> findDetailsById(@Param("id") Long id);
}
