package com.inkwell.bookshop.service;

import com.inkwell.bookshop.dto.LibraryEntry;
import com.inkwell.bookshop.model.MyBook;
import com.inkwell.bookshop.repository.MyBookRepository;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Set;
import java.util.stream.Collectors;

/** A customer's library of bought books. Purchases are created by {@link CheckoutService}. */
@Service
@Transactional(readOnly = true)
public class LibraryService {

    private final MyBookRepository repository;

    public LibraryService(MyBookRepository repository) {
        this.repository = repository;
    }

    public List<MyBook> library(Long customerId) {
        return repository.findByCustomerIdOrderByIdDesc(customerId);
    }

    /**
     * The library with one entry per book (most recently bought first), however many copies
     * were bought. A real shelf shows "Title ×2", not the same book twice.
     */
    public List<LibraryEntry> entries(Long customerId) {
        Map<Long, List<MyBook>> byBook = new LinkedHashMap<>();
        for (MyBook copy : library(customerId)) {   // newest first
            byBook.computeIfAbsent(copy.getBook().getId(), id -> new ArrayList<>()).add(copy);
        }
        List<LibraryEntry> entries = new ArrayList<>();
        for (List<MyBook> copies : byBook.values()) {
            MyBook newest = copies.get(0);
            entries.add(new LibraryEntry(newest.getBook(), copies.size(), newest.getId(),
                    newest.getPricePaid() != null ? newest.getPricePaid() : newest.getBook().getPrice()));
        }
        return entries;
    }

    /** Number of different books owned (copies of the same book count once). */
    public long count(Long customerId) {
        return ownedBookIds(customerId).size();
    }

    public Set<Long> ownedBookIds(Long customerId) {
        return library(customerId).stream().map(mb -> mb.getBook().getId()).collect(Collectors.toSet());
    }

    public boolean owns(Long customerId, Long bookId) {
        return repository.existsByCustomerIdAndBookId(customerId, bookId);
    }

    /** Removes one copy and returns the book's title, for the confirmation message. */
    @Transactional
    public String remove(Long customerId, Long myBookId) {
        MyBook myBook = repository.findById(myBookId)
                .filter(mb -> Objects.equals(mb.getCustomer().getId(), customerId))
                .orElseThrow(() -> new BusinessException("Book not found in your library."));
        repository.delete(myBook);
        return myBook.getBook().getTitle();
    }
}
