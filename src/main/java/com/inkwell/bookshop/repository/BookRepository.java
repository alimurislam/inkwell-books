package com.inkwell.bookshop.repository;

import com.inkwell.bookshop.model.Book;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.domain.Sort;
import org.springframework.data.jpa.repository.EntityGraph;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.List;
import java.util.Optional;

/**
 * Every finder that returns books for a page loads the author and publisher (and their
 * users) in the same query, instead of one extra query per book.
 */
public interface BookRepository extends JpaRepository<Book, Long> {

    @Override
    @EntityGraph(attributePaths = {"author.user", "publisher.user"})
    List<Book> findAll(Sort sort);

    @Override
    @EntityGraph(attributePaths = {"author.user", "publisher.user"})
    Page<Book> findAll(Pageable pageable);

    @Override
    @EntityGraph(attributePaths = {"author.user", "publisher.user"})
    Optional<Book> findById(Long id);

    @EntityGraph(attributePaths = {"author.user", "publisher.user"})
    List<Book> findByAuthorIdOrderByTitleAsc(Long authorId);

    @EntityGraph(attributePaths = {"author.user", "publisher.user"})
    List<Book> findByPublisherIdOrderByTitleAsc(Long publisherId);

    /**
     * The catalogue with optional filters: a case-insensitive search on title, author name and
     * publisher company ({@code q} empty = no search), in-stock only, and a price range
     * (null = no limit).
     */
    @EntityGraph(attributePaths = {"author.user", "publisher.user"})
    @Query(value = """
            SELECT b FROM Book b
            WHERE (:q = ''
                   OR LOWER(b.title) LIKE LOWER(CONCAT('%', :q, '%'))
                   OR LOWER(b.author.user.name) LIKE LOWER(CONCAT('%', :q, '%'))
                   OR LOWER(b.publisher.companyName) LIKE LOWER(CONCAT('%', :q, '%')))
              AND (:inStock = false OR (b.quantity > 0 AND (b.publishedDate IS NULL OR b.publishedDate <= :today)))
              AND (:minPrice IS NULL OR b.price >= :minPrice)
              AND (:maxPrice IS NULL OR b.price <= :maxPrice)
            """,
            countQuery = """
            SELECT COUNT(b) FROM Book b
            WHERE (:q = ''
                   OR LOWER(b.title) LIKE LOWER(CONCAT('%', :q, '%'))
                   OR LOWER(b.author.user.name) LIKE LOWER(CONCAT('%', :q, '%'))
                   OR LOWER(b.publisher.companyName) LIKE LOWER(CONCAT('%', :q, '%')))
              AND (:inStock = false OR (b.quantity > 0 AND (b.publishedDate IS NULL OR b.publishedDate <= :today)))
              AND (:minPrice IS NULL OR b.price >= :minPrice)
              AND (:maxPrice IS NULL OR b.price <= :maxPrice)
            """)
    Page<Book> search(@Param("q") String query,
                      @Param("inStock") boolean inStockOnly,
                      @Param("minPrice") BigDecimal minPrice,
                      @Param("maxPrice") BigDecimal maxPrice,
                      @Param("today") LocalDate today,
                      Pageable pageable);

    /** Books running low (the admin dashboard's restock list), emptiest first. */
    @EntityGraph(attributePaths = {"author.user", "publisher.user"})
    List<Book> findByQuantityLessThanEqualOrderByQuantityAscTitleAsc(int quantity);

    long countByAuthorId(Long authorId);

    long countByPublisherId(Long publisherId);

    /**
     * Atomically takes copies out of stock. Returns 0 (and changes nothing) when there
     * are fewer than {@code qty} copies left, so two customers can't buy the last copy.
     */
    @Modifying
    @Query("UPDATE Book b SET b.quantity = b.quantity - :qty WHERE b.id = :id AND b.quantity >= :qty")
    int decrementStock(@Param("id") Long id, @Param("qty") int qty);
}
