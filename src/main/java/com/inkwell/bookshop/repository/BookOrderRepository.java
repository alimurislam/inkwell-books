package com.inkwell.bookshop.repository;

import com.inkwell.bookshop.model.BookOrder;
import org.springframework.data.jpa.repository.EntityGraph;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;

import java.math.BigDecimal;
import java.util.List;
import java.util.Optional;

public interface BookOrderRepository extends JpaRepository<BookOrder, Long> {

    @EntityGraph(attributePaths = {"items"})
    List<BookOrder> findByCustomerIdOrderByPlacedAtDescIdDesc(Long customerId);

    /** Only returns the order if it belongs to this customer. */
    @EntityGraph(attributePaths = {"items", "items.book", "customer.user"})
    Optional<BookOrder> findByIdAndCustomerId(Long id, Long customerId);

    @EntityGraph(attributePaths = {"items", "items.book", "customer.user"})
    Optional<BookOrder> findWithItemsById(Long id);

    /** Every order, newest first (the admin's order list and dashboard). */
    @EntityGraph(attributePaths = {"items", "customer.user"})
    List<BookOrder> findAllByOrderByPlacedAtDescIdDesc();

    long countByCustomerId(Long customerId);

    @Query("SELECT DISTINCT i.book.id FROM OrderItem i")
    List<Long> orderedBookIds();

    /** True if any order includes this book (its receipts must keep pointing at it). */
    @Query("SELECT COUNT(i) > 0 FROM OrderItem i WHERE i.book.id = :bookId")
    boolean hasOrdersFor(@org.springframework.data.repository.query.Param("bookId") Long bookId);

    /**
     * Copies sold and revenue per book, from order lines (so removing a copy from a library
     * doesn't change sales), for one author, one publisher, or (both null) the whole store.
     * Rows: [bookId, copies, revenue].
     */
    @Query("""
            SELECT i.book.id, SUM(i.quantity), SUM(i.unitPrice * i.quantity)
            FROM OrderItem i
            WHERE (:authorId IS NULL OR i.book.author.id = :authorId)
              AND (:publisherId IS NULL OR i.book.publisher.id = :publisherId)
            GROUP BY i.book.id
            """)
    List<Object[]> salesByBook(@org.springframework.data.repository.query.Param("authorId") Long authorId,
                               @org.springframework.data.repository.query.Param("publisherId") Long publisherId);

    /** Number of different customers who ordered these books. */
    @Query("""
            SELECT COUNT(DISTINCT i.order.customer.id) FROM OrderItem i
            WHERE (:authorId IS NULL OR i.book.author.id = :authorId)
              AND (:publisherId IS NULL OR i.book.publisher.id = :publisherId)
            """)
    long readers(@org.springframework.data.repository.query.Param("authorId") Long authorId,
                 @org.springframework.data.repository.query.Param("publisherId") Long publisherId);

    @Query("SELECT COALESCE(SUM(o.total), 0) FROM BookOrder o")
    BigDecimal totalRevenue();
}
