package com.example.demo.daos;


import java.util.List;

import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.stereotype.Repository;

import com.example.demo.model.Product;


@Repository
public interface ProductRepository extends JpaRepository<Product, Integer> {
	Page<Product> findByDiscountGreaterThan(Double discount, Pageable pageable);
	
	List<Product> findByDiscountGreaterThan(Double discount);
	
	Page<Product> findBySubCategorySubCategoryName(String subCategoryName,Pageable pageable);
	
	@Query("SELECT p FROM Product p WHERE LOWER(p.name) LIKE LOWER(CONCAT('%', :query, '%')) "
			+ "OR LOWER(p.description) LIKE LOWER(CONCAT('%', :query, '%'))" )
	Page<Product> searchProducts(@Param("query") String query,Pageable pageable);

	
	@Query("SELECT p FROM Product p " +
		       "WHERE (LOWER(p.name) LIKE LOWER(CONCAT('%', :query, '%')) " +
		       "OR LOWER(p.description) LIKE LOWER(CONCAT('%', :query, '%')) " +
		       "OR LOWER(CAST(p.discount AS string)) LIKE LOWER(CONCAT('%', :query, '%'))) " +
		       "AND p.discount > 0")
		Page<Product> findByDiscountContainingIgnoreCase(@Param("query") String query, Pageable pageable);

	Page<Product> findByStockLessThanEqual(Integer stock, Pageable pageable);

	boolean existsByNameIgnoreCase(String name);
	
	@Query("SELECT p FROM Product p " +
		       "WHERE (LOWER(p.name) LIKE LOWER(CONCAT('%', :query, '%')) " +
		       "OR LOWER(p.description) LIKE LOWER(CONCAT('%', :query, '%')) " +
		       "OR LOWER(CAST(p.discount AS string)) LIKE LOWER(CONCAT('%', :query, '%'))) " +
		       "AND p.stock <= 0")
		Page<Product> findByOutofstockContainingIgnoreCase(@Param("query") String query, Pageable pageable);

	

	/** Atomically takes stock; returns 0 when there isn't enough left, so concurrent orders can't oversell. */
	@Modifying
	@Query("UPDATE Product p SET p.stock = p.stock - :qty WHERE p.id = :id AND p.stock >= :qty")
	int reserveStock(@Param("id") int id, @Param("qty") int qty);

	@Modifying
	@Query("UPDATE Product p SET p.stock = p.stock + :qty WHERE p.id = :id")
	int releaseStock(@Param("id") int id, @Param("qty") int qty);

	List<Product> findTop8ByOrderByCreatedTimeDesc();

	List<Product> findTop8ByDiscountGreaterThanOrderByDiscountDesc(Double discount);

	long countByStockLessThanEqual(Integer stock);

	/** Storefront browse: optional department, sub-category and text filters. */
	@Query("SELECT p FROM Product p WHERE (:sub IS NULL OR p.subCategory.subCategoryId = :sub)"
			+ " AND (:cat IS NULL OR p.subCategory.category.categoryId = :cat) AND (:q IS NULL"
			+ " OR LOWER(p.name) LIKE LOWER(CONCAT('%', :q, '%')) OR LOWER(p.description) LIKE LOWER(CONCAT('%', :q, '%')))")
	Page<Product> browse(@Param("cat") Integer cat, @Param("sub") Integer sub, @Param("q") String q,
			Pageable pageable);
}
