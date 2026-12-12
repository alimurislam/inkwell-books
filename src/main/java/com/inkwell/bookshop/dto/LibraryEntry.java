package com.inkwell.bookshop.dto;

import com.inkwell.bookshop.model.Book;

import java.math.BigDecimal;

/**
 * One book in a customer's library, however many copies they bought.
 *
 * @param copyId    id of one purchase row: removing the entry removes this one copy
 * @param pricePaid what was paid for the most recent copy (the book's price for old rows without one)
 */
public record LibraryEntry(Book book, int copies, Long copyId, BigDecimal pricePaid) {

    // JavaBean-style getters so Thymeleaf expressions such as ${entry.book} can read the fields
    public Book getBook() { return book; }
    public int getCopies() { return copies; }
    public Long getCopyId() { return copyId; }
    public BigDecimal getPricePaid() { return pricePaid; }
}
