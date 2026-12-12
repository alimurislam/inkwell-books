package com.inkwell.bookshop.model;

import jakarta.persistence.*;

import java.time.LocalDateTime;

/** A customer's place in a book they own: a status and a bookmark (the page they are on). */
@Entity
@Table(name = "reading_progress",
        uniqueConstraints = @UniqueConstraint(name = "unique_progress", columnNames = {"customer_id", "book_id"}))
public class ReadingProgress {

    public enum Status {
        NOT_STARTED("Not started"), READING("Reading"), FINISHED("Finished");

        private final String label;

        Status(String label) { this.label = label; }

        public String getLabel() { return label; }
    }

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @ManyToOne(optional = false)
    private CustomerProfile customer;

    @ManyToOne(optional = false)
    private Book book;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 20)
    private Status status = Status.NOT_STARTED;

    @Column(nullable = false)
    private int currentPage;

    @Column(nullable = false)
    private LocalDateTime updatedAt;

    /** Percent read, when the book's page count is known; otherwise null. */
    public Integer getPercent() {
        if (status == Status.FINISHED) return 100;
        Integer pages = book.getPages();
        if (pages == null || pages <= 0) return null;
        return Math.min(100, (int) Math.round(currentPage * 100.0 / pages));
    }

    public Long getId() { return id; }
    public void setId(Long id) { this.id = id; }

    public CustomerProfile getCustomer() { return customer; }
    public void setCustomer(CustomerProfile customer) { this.customer = customer; }

    public Book getBook() { return book; }
    public void setBook(Book book) { this.book = book; }

    public Status getStatus() { return status; }
    public void setStatus(Status status) { this.status = status; }

    public int getCurrentPage() { return currentPage; }
    public void setCurrentPage(int currentPage) { this.currentPage = currentPage; }

    public LocalDateTime getUpdatedAt() { return updatedAt; }
    public void setUpdatedAt(LocalDateTime updatedAt) { this.updatedAt = updatedAt; }
}
