package com.maelowo.maelowo.repository;

import com.maelowo.maelowo.entity.Category;
import com.maelowo.maelowo.dto.CategorySummary;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.stereotype.Repository;

import java.util.List;
import java.util.Optional;

@Repository
public interface CategoryRepository extends JpaRepository<Category, Long> {

    boolean existsByNameIgnoreCase(String name);

    boolean existsByNameIgnoreCaseAndIdNot(String name, Long id);

    Optional<Category> findByNameIgnoreCase(String name);

    List<Category> findAllByOrderByNameAsc();

    @Query("""
            select new com.maelowo.maelowo.dto.CategorySummary(c.id, c.name, count(p.id))
            from Category c left join Product p on p.category = c
            group by c.id, c.name
            order by c.name
            """)
    List<CategorySummary> findCategorySummaries();
}
