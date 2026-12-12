package com.inkwell.bookshop.model;

import jakarta.persistence.*;

@Entity
public class CartItem {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @ManyToOne
    private CustomerProfile customer;

    @ManyToOne
    private Book book;

    private int quantity;

    // --- Getters and Setters ---

    public Long getId() {
        return id;
    }

    public void setId(Long id) {
        this.id = id;
    }

    public CustomerProfile getCustomer() {
        return customer;
    }

    public void setCustomer(CustomerProfile customer) {
        this.customer = customer;
    }

    public Book getBook() {
        return book;
    }

    public void setBook(Book book) {
        this.book = book;
    }

    public int getQuantity() {
        return quantity;
    }

    public void setQuantity(int quantity) {
        this.quantity = quantity;
    }

    /** Price times quantity; zero when the book has no price. */
    public java.math.BigDecimal getSubtotal() {
        java.math.BigDecimal price = book == null || book.getPrice() == null ? java.math.BigDecimal.ZERO : book.getPrice();
        return price.multiply(java.math.BigDecimal.valueOf(quantity));
    }
}
