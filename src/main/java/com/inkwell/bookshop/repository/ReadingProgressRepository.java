package com.inkwell.bookshop.repository;

import com.inkwell.bookshop.model.ReadingProgress;
import org.springframework.data.jpa.repository.EntityGraph;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;
import java.util.Optional;

public interface ReadingProgressRepository extends JpaRepository<ReadingProgress, Long> {

    @EntityGraph(attributePaths = {"book.author.user", "book.publisher.user"})
    List<ReadingProgress> findByCustomerIdOrderByUpdatedAtDesc(Long customerId);

    Optional<ReadingProgress> findByCustomerIdAndBookId(Long customerId, Long bookId);
}
