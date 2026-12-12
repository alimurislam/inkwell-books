package com.inkwell.bookshop.dto;

import java.math.BigDecimal;
import java.util.Map;

/**
 * Sales of a set of books (one author's, one publisher's, or the whole store), counted from
 * order lines at the price paid. Removing a copy from a library doesn't change them.
 *
 * @param byBook sales per book id; books that never sold are missing
 */
public record SalesSummary(long copies, BigDecimal revenue, long readers, Map<Long, BookSales> byBook) {

    public static final SalesSummary NONE = new SalesSummary(0, BigDecimal.ZERO, 0, Map.of());

    /** Sales of one book. */
    public record BookSales(long copies, BigDecimal revenue) {
        public long getCopies() { return copies; }
        public BigDecimal getRevenue() { return revenue; }
    }

    public BookSales of(Long bookId) {
        return byBook.getOrDefault(bookId, new BookSales(0, BigDecimal.ZERO));
    }

    // Getters for Thymeleaf
    public long getCopies() { return copies; }
    public BigDecimal getRevenue() { return revenue; }
    public long getReaders() { return readers; }
    public Map<Long, BookSales> getByBook() { return byBook; }
}
