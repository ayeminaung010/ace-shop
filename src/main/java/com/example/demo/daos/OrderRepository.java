package com.example.demo.daos;


import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import java.util.List;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.stereotype.Repository;

import com.example.demo.model.Order;

@Repository
public interface OrderRepository  extends JpaRepository<Order, Integer>{
	Page<Order> findByStatus(String status,Pageable pageable);
	
	Page<Order> findByOrderNumberContainingIgnoreCase(String query,Pageable pageable);
	Page<Order> findAll(Pageable pageable);
	
	Page<Order> findByOrderNumberContainingIgnoreCaseAndStatus(String orderNumber, String status,Pageable pageable);
	
	Page<Order> findByUserId(Integer id,Pageable pageable);

	long countByStatus(String status);

	boolean existsByUserId(int userId);

	@Query("SELECT COALESCE(SUM(o.totalPrice), 0) FROM Order o WHERE o.status = :status")
	double sumTotalByStatus(String status);

	List<Order> findTop6ByOrderByCreatedTimeDesc();
}
