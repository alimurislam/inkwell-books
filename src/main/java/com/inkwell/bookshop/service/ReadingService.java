package com.inkwell.bookshop.service;

import com.inkwell.bookshop.model.Book;
import com.inkwell.bookshop.model.ReadingProgress;
import com.inkwell.bookshop.model.ReadingProgress.Status;
import com.inkwell.bookshop.repository.BookRepository;
import com.inkwell.bookshop.repository.CustomerProfileRepository;
import com.inkwell.bookshop.repository.MyBookRepository;
import com.inkwell.bookshop.repository.ReadingProgressRepository;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.Clock;
import java.time.LocalDateTime;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/** Reading status and bookmarks for the books in a customer's library. */
@Service
@Transactional(readOnly = true)
public class ReadingService {

    private final ReadingProgressRepository progressRepository;
    private final MyBookRepository myBookRepository;
    private final BookRepository bookRepository;
    private final CustomerProfileRepository customerRepository;
    private final Clock clock;

    public ReadingService(ReadingProgressRepository progressRepository, MyBookRepository myBookRepository,
                          BookRepository bookRepository, CustomerProfileRepository customerRepository, Clock clock) {
        this.progressRepository = progressRepository;
        this.myBookRepository = myBookRepository;
        this.bookRepository = bookRepository;
        this.customerRepository = customerRepository;
        this.clock = clock;
    }

    /** Progress per book id, most recently updated first. Books never touched are missing. */
    public Map<Long, ReadingProgress> progressOf(Long customerId) {
        Map<Long, ReadingProgress> map = new LinkedHashMap<>();
        progressRepository.findByCustomerIdOrderByUpdatedAtDesc(customerId)
                .forEach(p -> map.put(p.getBook().getId(), p));
        return map;
    }

    /** Books the customer is reading now and still owns, most recently updated first. */
    public List<ReadingProgress> currentlyReading(Long customerId, int count) {
        return progressRepository.findByCustomerIdOrderByUpdatedAtDesc(customerId).stream()
                .filter(p -> p.getStatus() == Status.READING)
                .filter(p -> myBookRepository.existsByCustomerIdAndBookId(customerId, p.getBook().getId()))
                .limit(count)
                .toList();
    }

    /**
     * Saves a status and bookmark for a book the customer owns. A page past the start marks a
     * "not started" book as reading; "finished" moves the bookmark to the last page.
     *
     * @return the saved progress
     */
    @Transactional
    public ReadingProgress update(Long customerId, Long bookId, Status status, Integer page) {
        if (!myBookRepository.existsByCustomerIdAndBookId(customerId, bookId)) {
            throw new BusinessException("You can only track books in your library.");
        }
        Book book = bookRepository.findById(bookId).orElseThrow(() -> new NotFoundException("Book not found."));
        int current = page == null ? 0 : page;
        if (current < 0) {
            throw new BusinessException("The page can't be negative.");
        }
        if (book.getPages() != null && current > book.getPages()) {
            throw new BusinessException("\"" + book.getTitle() + "\" has " + book.getPages() + " pages.");
        }
        Status newStatus = status == null ? Status.NOT_STARTED : status;
        if (newStatus == Status.NOT_STARTED && current > 0) {
            newStatus = Status.READING;
        }
        if (newStatus == Status.FINISHED && book.getPages() != null) {
            current = book.getPages();
        }

        ReadingProgress progress = progressRepository.findByCustomerIdAndBookId(customerId, bookId)
                .orElseGet(() -> {
                    ReadingProgress p = new ReadingProgress();
                    p.setCustomer(customerRepository.getReferenceById(customerId));
                    p.setBook(book);
                    return p;
                });
        progress.setStatus(newStatus);
        progress.setCurrentPage(current);
        progress.setUpdatedAt(LocalDateTime.now(clock));
        return progressRepository.save(progress);
    }
}
