package com.inkwell.bookshop.service;

import com.inkwell.bookshop.model.Book;
import com.inkwell.bookshop.repository.BookRepository;
import com.inkwell.bookshop.repository.BookOrderRepository;
import com.inkwell.bookshop.repository.MyBookRepository;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Pageable;
import org.springframework.data.domain.Sort;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.time.Clock;
import java.time.LocalDate;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.function.Function;
import java.util.stream.Collectors;

/** The catalogue as customers and admins see it. Author/publisher changes are in {@link BookManagementService}. */
@Service
@Transactional(readOnly = true)
public class BookService {

    private final BookRepository bookRepository;
    private final MyBookRepository myBookRepository;
    private final Clock clock;
    private final BookOrderRepository orderRepository;

    public BookService(BookRepository bookRepository, MyBookRepository myBookRepository, Clock clock,
                       BookOrderRepository orderRepository) {
        this.orderRepository = orderRepository;
        this.clock = clock;
        this.bookRepository = bookRepository;
        this.myBookRepository = myBookRepository;
    }

    public List<Book> findAll() {
        return bookRepository.findAll(Sort.by("title"));
    }

    public List<Book> newest(int count) {
        return bookRepository.findAll(PageRequest.of(0, count, Sort.by(Sort.Direction.DESC, "id"))).getContent();
    }

    /** The filters a catalogue visitor can set. Prices are null when not limited. */
    public record CatalogFilter(String query, boolean inStockOnly, BigDecimal minPrice, BigDecimal maxPrice) {

        public static final CatalogFilter NONE = new CatalogFilter("", false, null, null);

        public CatalogFilter {
            query = query == null ? "" : query.strip();
            // Negative limits mean nothing; a reversed range is swapped instead of showing no books
            if (minPrice != null && minPrice.signum() < 0) minPrice = null;
            if (maxPrice != null && maxPrice.signum() < 0) maxPrice = null;
            if (minPrice != null && maxPrice != null && minPrice.compareTo(maxPrice) > 0) {
                BigDecimal swap = minPrice;
                minPrice = maxPrice;
                maxPrice = swap;
            }
        }

        public boolean hasFilters() {
            return inStockOnly || minPrice != null || maxPrice != null;
        }

        public boolean isEmpty() {
            return query.isEmpty() && !hasFilters();
        }
    }

    /** All books, or only those matching the search text and filters. */
    public Page<Book> browse(CatalogFilter filter, Pageable pageable) {
        return filter.isEmpty()
                ? bookRepository.findAll(pageable)
                : bookRepository.search(filter.query(), filter.inStockOnly(), filter.minPrice(), filter.maxPrice(),
                        LocalDate.now(clock), pageable);
    }

    public Book get(Long id) {
        return bookRepository.findById(id).orElseThrow(() -> new NotFoundException("Book not found."));
    }

    /** The books with these ids, in the same order; ids of deleted books are skipped. */
    public List<Book> findInOrder(List<Long> ids) {
        if (ids == null || ids.isEmpty()) return List.of();
        Map<Long, Book> byId = bookRepository.findAllById(ids).stream()
                .collect(Collectors.toMap(Book::getId, Function.identity()));
        return ids.stream().map(byId::get).filter(Objects::nonNull).toList();
    }

    public List<Book> byAuthor(Long authorId) {
        return bookRepository.findByAuthorIdOrderByTitleAsc(authorId);
    }

    public List<Book> byPublisher(Long publisherId) {
        return bookRepository.findByPublisherIdOrderByTitleAsc(publisherId);
    }

    /**
     * Books that can't be deleted because customers own them or orders list them. Pages hide
     * the Delete button for these instead of offering an action that would be refused.
     */
    public java.util.Set<Long> lockedBookIds() {
        java.util.Set<Long> ids = new java.util.HashSet<>(myBookRepository.ownedBookIds());
        ids.addAll(orderRepository.orderedBookIds());
        return ids;
    }

    /** Books with this many copies or fewer left. */
    public List<Book> lowStock(int threshold) {
        return bookRepository.findByQuantityLessThanEqualOrderByQuantityAscTitleAsc(threshold);
    }

    public long count() {
        return bookRepository.count();
    }

    /** Refuses with a {@link BusinessException} if customers have bought the book. */
    @Transactional
    public void delete(Long id) {
        // Purchased books are referenced by customers' libraries (ON DELETE RESTRICT)
        if (myBookRepository.existsByBookId(id) || orderRepository.hasOrdersFor(id)) {
            throw new BusinessException("This book has already been bought by customers, so it can't be deleted.");
        }
        // Cart items for this book are removed by ON DELETE CASCADE in the schema
        bookRepository.deleteById(id);
    }
}
