package com.maelowo.maelowo.repository;

import com.maelowo.maelowo.entity.Customer;
import com.maelowo.maelowo.dto.CustomerSummary;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.stereotype.Repository;

import java.util.List;

@Repository
public interface CustomerRepository extends JpaRepository<Customer, Long> {

    @Query("""
            select new com.maelowo.maelowo.dto.CustomerSummary(
                c.id, c.fullName, c.email, c.phone, c.registeredAt, count(o.id))
            from Customer c left join CustomerOrder o on o.customer = c
            where (:search is null or :search = ''
                or lower(c.fullName) like lower(concat('%', :search, '%'))
                or lower(coalesce(c.email, '')) like lower(concat('%', :search, '%'))
                or coalesce(c.phone, '') like concat('%', :search, '%'))
            group by c.id, c.fullName, c.email, c.phone, c.registeredAt
            order by c.registeredAt desc
            """)
    List<CustomerSummary> searchCustomerSummaries(@Param("search") String search);

    List<Customer> findTop5ByOrderByRegisteredAtDesc();
}
