package com.inkwell.bookshop.repository;

import com.inkwell.bookshop.model.CartItem;
import org.springframework.data.jpa.repository.EntityGraph;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.util.List;
import java.util.Optional;

public interface CartItemRepository extends JpaRepository<CartItem, Long> {

    @EntityGraph(attributePaths = {"book.author.user", "book.publisher.user", "customer.user"})
    List<CartItem> findByCustomerIdOrderByIdAsc(Long customerId);

    Optional<CartItem> findByCustomerIdAndBookId(Long customerId, Long bookId);

    // Used for ownership checks: only finds the item if it belongs to this customer
    Optional<CartItem> findByIdAndCustomerId(Long id, Long customerId);

    boolean existsByCustomerIdAndBookId(Long customerId, Long bookId);

    @Query("SELECT COALESCE(SUM(c.quantity), 0) FROM CartItem c WHERE c.customer.id = :customerId")
    long sumQuantityByCustomerId(@Param("customerId") Long customerId);

    @Modifying
    @Query("DELETE FROM CartItem c WHERE c.customer.id = :customerId")
    void deleteByCustomerId(@Param("customerId") Long customerId);
}
