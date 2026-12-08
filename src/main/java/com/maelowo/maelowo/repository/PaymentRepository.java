package com.maelowo.maelowo.repository;

import com.maelowo.maelowo.entity.Payment;
import com.maelowo.maelowo.entity.PaymentStatus;
import org.springframework.data.jpa.repository.EntityGraph;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.stereotype.Repository;

import java.math.BigDecimal;
import java.util.List;

@Repository
public interface PaymentRepository extends JpaRepository<Payment, Long> {

    @EntityGraph(attributePaths = {"order", "order.customer"})
    @Query("""
            select distinct p from Payment p
            join p.order o
            join o.customer c
            where (:search is null or :search = ''
                or lower(o.reference) like lower(concat('%', :search, '%'))
                or lower(coalesce(p.transactionReference, '')) like lower(concat('%', :search, '%'))
                or lower(c.fullName) like lower(concat('%', :search, '%')))
              and (:status is null or p.status = :status)
            order by p.paymentDate desc
            """)
    List<Payment> searchPayments(
            @Param("search") String search,
            @Param("status") PaymentStatus status);

    @Query("select coalesce(sum(p.amount), 0) from Payment p where p.status = :status")
    BigDecimal sumAmountByStatus(@Param("status") PaymentStatus status);
}
