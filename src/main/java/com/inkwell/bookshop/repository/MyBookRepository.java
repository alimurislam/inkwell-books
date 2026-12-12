package com.inkwell.bookshop.repository;

import com.inkwell.bookshop.model.MyBook;
import org.springframework.data.jpa.repository.EntityGraph;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;

public interface MyBookRepository extends JpaRepository<MyBook, Long> {

    @EntityGraph(attributePaths = {"book.author.user", "book.publisher.user", "customer.user"})
    List<MyBook> findByCustomerIdOrderByIdDesc(Long customerId);

    boolean existsByBookId(Long bookId);

    @org.springframework.data.jpa.repository.Query("SELECT DISTINCT mb.book.id FROM MyBook mb")
    List<Long> ownedBookIds();

    boolean existsByCustomerIdAndBookId(Long customerId, Long bookId);
}
