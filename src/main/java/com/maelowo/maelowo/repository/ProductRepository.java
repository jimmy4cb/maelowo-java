
package com.maelowo.maelowo.repository;

import com.maelowo.maelowo.dto.ProductResponse;
import com.maelowo.maelowo.entity.Product;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.EntityGraph;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.stereotype.Repository;

import java.math.BigDecimal;
import java.util.List;
import java.util.Optional;

@Repository
public interface ProductRepository extends JpaRepository<Product, Long> {

    List<Product> findByActiveTrue();

    @EntityGraph(attributePaths = "category")
    Optional<Product> findByIdAndActiveTrue(Long id);

    @EntityGraph(attributePaths = "category")
    @Query(value = """
            select p from Product p
            left join p.category category
            where p.active = true
              and (:search is null or :search = ''
                   or lower(p.name) like lower(concat('%', :search, '%'))
                   or lower(coalesce(p.sku, '')) like lower(concat('%', :search, '%'))
                   or lower(coalesce(p.description, '')) like lower(concat('%', :search, '%'))
                   or lower(coalesce(category.name, '')) like lower(concat('%', :search, '%')))
              and (:categoryId is null or category.id = :categoryId)
              and (:minimumPrice is null or p.price >= :minimumPrice)
              and (:maximumPrice is null or p.price <= :maximumPrice)
            """,
            countQuery = """
                    select count(p) from Product p
                    left join p.category category
                    where p.active = true
                      and (:search is null or :search = ''
                           or lower(p.name) like lower(concat('%', :search, '%'))
                           or lower(coalesce(p.sku, '')) like lower(concat('%', :search, '%'))
                           or lower(coalesce(p.description, '')) like lower(concat('%', :search, '%'))
                           or lower(coalesce(category.name, '')) like lower(concat('%', :search, '%')))
                      and (:categoryId is null or category.id = :categoryId)
                      and (:minimumPrice is null or p.price >= :minimumPrice)
                      and (:maximumPrice is null or p.price <= :maximumPrice)
                    """)
    Page<Product> searchActiveCatalogProducts(
            @Param("search") String search,
            @Param("categoryId") Long categoryId,
            @Param("minimumPrice") BigDecimal minimumPrice,
            @Param("maximumPrice") BigDecimal maximumPrice,
            Pageable pageable);

    @Query("""
            select new com.maelowo.maelowo.dto.ProductResponse(
                p.id, p.name, p.sku, category.name, p.description, p.price, p.imageUrl,
                case when p.stockQuantity > 0 then true else false end)
            from Product p
            left join p.category category
            where p.active = true
            order by p.name
            """)
    List<ProductResponse> findActiveProductResponses();

    @Query("""
            select new com.maelowo.maelowo.dto.ProductResponse(
                p.id, p.name, p.sku, category.name, p.description, p.price, p.imageUrl,
                case when p.stockQuantity > 0 then true else false end)
            from Product p
            left join p.category category
            where p.id = :id and p.active = true
            """)
    Optional<ProductResponse> findActiveProductResponseById(@Param("id") Long id);

    @Query("""
            select new com.maelowo.maelowo.dto.ProductResponse(
                p.id, p.name, p.sku, category.name, p.description, p.price, p.imageUrl,
                case when p.stockQuantity > 0 then true else false end)
            from Product p
            left join p.category category
            where p.id = :id
            """)
    Optional<ProductResponse> findProductResponseById(@Param("id") Long id);

    List<Product> findByNameContainingIgnoreCase(String name);

    boolean existsBySkuIgnoreCaseAndIdNot(String sku, Long id);

    boolean existsBySkuIgnoreCase(String sku);

    Optional<Product> findBySkuIgnoreCase(String sku);

    boolean existsByCategory_Id(Long categoryId);

    List<Product> findAllByCategory_IdOrderByNameAsc(Long categoryId);

    List<Product> findByStockQuantityLessThanEqualOrderByStockQuantityAscNameAsc(Integer threshold);

    @Query("select coalesce(sum(p.stockQuantity), 0) from Product p")
    long sumStockQuantity();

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
