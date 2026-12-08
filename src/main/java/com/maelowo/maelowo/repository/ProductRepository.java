
package com.maelowo.maelowo.repository;

import com.maelowo.maelowo.entity.Product;
import jakarta.persistence.LockModeType;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.stereotype.Repository;

import java.util.List;
import java.util.Optional;

@Repository
public interface ProductRepository extends JpaRepository<Product, Long> {

    List<Product> findByActiveTrue();

    List<Product> findByNameContainingIgnoreCase(String name);

    boolean existsBySkuIgnoreCaseAndIdNot(String sku, Long id);

    boolean existsBySkuIgnoreCase(String sku);

    Optional<Product> findBySkuIgnoreCase(String sku);

    boolean existsByCategory_Id(Long categoryId);

    List<Product> findAllByCategory_IdOrderByNameAsc(Long categoryId);

    List<Product> findByStockQuantityLessThanEqualOrderByStockQuantityAscNameAsc(Integer threshold);

    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("select p from Product p where p.id = :id")
    Optional<Product> findByIdForInventoryUpdate(@Param("id") Long id);

    @Query("""
            select p from Product p
            where (:search is null or :search = ''
                or lower(p.name) like lower(concat('%', :search, '%'))
                or lower(coalesce(p.sku, '')) like lower(concat('%', :search, '%')))
            order by p.name
            """)
    List<Product> searchInventoryProducts(@Param("search") String search);

    @Query("""
            select p from Product p
            where (:search is null or :search = ''
                or lower(p.name) like lower(concat('%', :search, '%'))
                or lower(coalesce(p.sku, '')) like lower(concat('%', :search, '%')))
              and (:categoryId is null or p.category.id = :categoryId)
              and (:active is null or p.active = :active)
            order by p.name
            """)
    List<Product> searchAdminProducts(
            @Param("search") String search,
            @Param("categoryId") Long categoryId,
            @Param("active") Boolean active);
}
