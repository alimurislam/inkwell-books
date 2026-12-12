package com.inkwell.bookshop.service;

import com.inkwell.bookshop.dto.RosterEntry;
import com.inkwell.bookshop.dto.SalesSummary;
import com.inkwell.bookshop.dto.SalesSummary.BookSales;
import com.inkwell.bookshop.model.Book;
import com.inkwell.bookshop.repository.BookOrderRepository;
import com.inkwell.bookshop.service.BookManagementService.Owner;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.util.Comparator;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/** Sales figures for author and publisher dashboards and the admin dashboard. */
@Service
@Transactional(readOnly = true)
public class SalesService {

    private final BookOrderRepository orderRepository;

    public SalesService(BookOrderRepository orderRepository) {
        this.orderRepository = orderRepository;
    }

    /** Sales of an author's or a publisher's books. */
    public SalesSummary salesOf(Owner owner, Long ownerId) {
        Long authorId = owner == Owner.AUTHOR ? ownerId : null;
        Long publisherId = owner == Owner.PUBLISHER ? ownerId : null;
        return summary(authorId, publisherId);
    }

    /** Sales of the whole store. */
    public SalesSummary storeSales() {
        return summary(null, null);
    }

    private SalesSummary summary(Long authorId, Long publisherId) {
        Map<Long, BookSales> byBook = new HashMap<>();
        long copies = 0;
        BigDecimal revenue = BigDecimal.ZERO;
        for (Object[] row : orderRepository.salesByBook(authorId, publisherId)) {
            long bookCopies = ((Number) row[1]).longValue();
            BigDecimal bookRevenue = toBigDecimal(row[2]);
            byBook.put(((Number) row[0]).longValue(), new BookSales(bookCopies, bookRevenue));
            copies += bookCopies;
            revenue = revenue.add(bookRevenue);
        }
        return new SalesSummary(copies, revenue, orderRepository.readers(authorId, publisherId), byBook);
    }

    /**
     * The people an owner works with: a publisher's authors, or an author's publishers,
     * with how many of the owner's books they share. Most books first.
     */
    public List<RosterEntry> roster(Owner owner, List<Book> ownedBooks) {
        Map<Long, RosterEntry> entries = new LinkedHashMap<>();
        for (Book book : ownedBooks) {
            boolean publisherView = owner == Owner.PUBLISHER;
            Long id = publisherView ? book.getAuthor().getId() : book.getPublisher().getId();
            String name = publisherView ? book.getAuthor().getUser().getName() : book.getPublisher().getCompanyName();
            String url = (publisherView ? "/authors/" : "/publishers/") + id;
            entries.merge(id, new RosterEntry(id, name, url, 1),
                    (a, b) -> new RosterEntry(a.id(), a.name(), a.url(), a.books() + 1));
        }
        return entries.values().stream()
                .sorted(Comparator.comparingLong(RosterEntry::books).reversed().thenComparing(RosterEntry::name))
                .toList();
    }

    private static BigDecimal toBigDecimal(Object value) {
        if (value instanceof BigDecimal bd) return bd;
        if (value instanceof Number n) return new BigDecimal(n.toString());
        return BigDecimal.ZERO;
    }
}
