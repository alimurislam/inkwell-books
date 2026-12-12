package com.inkwell.bookshop.service;

import com.inkwell.bookshop.model.Book;
import com.inkwell.bookshop.model.MyBook;
import com.inkwell.bookshop.repository.BookRepository;
import com.inkwell.bookshop.repository.MyBookRepository;
import org.springframework.data.domain.Sort;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.Clock;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashSet;
import java.util.List;
import java.util.Set;

/**
 * "Recommended for you": books the customer doesn't own yet, by authors they have bought
 * before first, then from publishers they have bought from, then the newest books. Only
 * books that are out and in stock are suggested.
 */
@Service
@Transactional(readOnly = true)
public class RecommendationService {

    private final BookRepository bookRepository;
    private final MyBookRepository myBookRepository;
    private final Clock clock;

    public RecommendationService(BookRepository bookRepository, MyBookRepository myBookRepository, Clock clock) {
        this.bookRepository = bookRepository;
        this.myBookRepository = myBookRepository;
        this.clock = clock;
    }

    public List<Book> forCustomer(Long customerId, int count) {
        List<MyBook> owned = myBookRepository.findByCustomerIdOrderByIdDesc(customerId);
        Set<Long> ownedIds = new HashSet<>();
        Set<Long> authors = new HashSet<>();
        Set<Long> publishers = new HashSet<>();
        for (MyBook mb : owned) {
            ownedIds.add(mb.getBook().getId());
            if (mb.getBook().getAuthor() != null) authors.add(mb.getBook().getAuthor().getId());
            if (mb.getBook().getPublisher() != null) publishers.add(mb.getBook().getPublisher().getId());
        }

        List<Book> candidates = bookRepository.findAll(Sort.by(Sort.Direction.DESC, "publishedDate").and(Sort.by("title")))
                .stream()
                .filter(b -> !ownedIds.contains(b.getId()))
                .filter(b -> b.getQuantity() > 0 && b.isReleased(clock))
                .toList();

        // Rank: same author (0), same publisher (1), anything else (2); newest first within a rank
        List<Book> ranked = new ArrayList<>(candidates);
        ranked.sort(Comparator.comparingInt((Book b) -> rank(b, authors, publishers)));
        return ranked.stream().limit(count).toList();
    }

    private static int rank(Book book, Set<Long> authors, Set<Long> publishers) {
        if (book.getAuthor() != null && authors.contains(book.getAuthor().getId())) return 0;
        if (book.getPublisher() != null && publishers.contains(book.getPublisher().getId())) return 1;
        return 2;
    }
}
