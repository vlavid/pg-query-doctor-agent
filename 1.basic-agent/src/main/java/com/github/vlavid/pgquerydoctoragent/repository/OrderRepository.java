package com.github.vlavid.pgquerydoctoragent.repository;

import com.github.vlavid.pgquerydoctoragent.entity.Order;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.stereotype.Repository;

import java.time.LocalDateTime;
import java.util.List;

/**
 * Repositorio Spring Data JPA para Orders
 */
@Repository
public interface OrderRepository extends JpaRepository<Order, Long> {

    List<Order> findByUserId(Long userId);

    List<Order> findByStatus(String status);

    @Query("SELECT o FROM Order o WHERE o.createdAt >= :since ORDER BY o.createdAt DESC")
    List<Order> findRecentOrders(LocalDateTime since);

    @Query(value = "SELECT COUNT(*), SUM(total_amount) FROM orders WHERE user_id = :userId", nativeQuery = true)
    Object[] getOrderStatsByUserId(Long userId);
}
