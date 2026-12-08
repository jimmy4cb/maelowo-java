package com.maelowo.maelowo.repository;

import com.maelowo.maelowo.entity.Payment;
import com.maelowo.maelowo.entity.PaymentStatus;
import com.maelowo.maelowo.dto.DailySalesProjection;
import com.maelowo.maelowo.dto.MonthlySalesProjection;
import org.springframework.data.jpa.repository.EntityGraph;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.stereotype.Repository;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.List;

@Repository
public interface PaymentRepository extends JpaRepository<Payment, Long> {

    List<Payment> findAllByOrder_Id(Long orderId);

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

    @Query("""
            select coalesce(sum(p.amount), 0) from Payment p
            where p.status = :status
              and p.paymentDate >= :startInclusive
              and p.paymentDate < :endExclusive
            """)
    BigDecimal sumAmountByStatusBetween(
            @Param("status") PaymentStatus status,
            @Param("startInclusive") LocalDateTime startInclusive,
            @Param("endExclusive") LocalDateTime endExclusive);

    long countByStatusAndPaymentDateGreaterThanEqualAndPaymentDateLessThan(
            PaymentStatus status,
            LocalDateTime startInclusive,
            LocalDateTime endExclusive);

    @Query(value = """
            select date_format(payment_date, '%Y-%m-%d') as salesDate,
                   sum(amount) as revenue,
                   count(*) as paymentCount
            from payments
            where status = 'PAID'
              and payment_date >= :startInclusive
              and payment_date < :endExclusive
            group by date_format(payment_date, '%Y-%m-%d')
            order by salesDate
            """, nativeQuery = true)
    List<DailySalesProjection> findPaidSalesByDay(
            @Param("startInclusive") LocalDateTime startInclusive,
            @Param("endExclusive") LocalDateTime endExclusive);

    @Query(value = """
            select date_format(payment_date, '%Y-%m') as salesMonth,
                   sum(amount) as revenue,
                   count(*) as paymentCount
            from payments
            where status = 'PAID'
              and payment_date >= :startInclusive
              and payment_date < :endExclusive
            group by date_format(payment_date, '%Y-%m')
            order by salesMonth
            """, nativeQuery = true)
    List<MonthlySalesProjection> findPaidSalesByMonth(
            @Param("startInclusive") LocalDateTime startInclusive,
            @Param("endExclusive") LocalDateTime endExclusive);
}
