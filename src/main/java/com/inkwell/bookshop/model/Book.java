package com.inkwell.bookshop.model;

import jakarta.persistence.*;
import org.springframework.format.annotation.DateTimeFormat;

import java.math.BigDecimal;
import java.time.Clock;
import java.time.LocalDate;

@Entity
public class Book {
    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    private String title;
    private String description;
    private BigDecimal price;
    private int quantity;

    // Bound directly from <input type="date"> (yyyy-MM-dd); an empty field becomes null
    @DateTimeFormat(iso = DateTimeFormat.ISO.DATE)
    private LocalDate publishedDate;

    // Optional page count; lets readers track progress as a percentage
    private Integer pages;

    @ManyToOne
    private AuthorProfile author;

    @ManyToOne
    private PublisherProfile publisher;

    // Getters and Setters
    public Long getId() { return id; }
    public void setId(Long id) { this.id = id; }

    public String getTitle() { return title; }
    public void setTitle(String title) { this.title = title; }

    public String getDescription() { return description; }
    public void setDescription(String description) { this.description = description; }

    public BigDecimal getPrice() { return price; }
    public void setPrice(BigDecimal price) { this.price = price; }

    public int getQuantity() { return quantity; }
    public void setQuantity(int quantity) { this.quantity = quantity; }

    public LocalDate getPublishedDate() { return publishedDate; }
    public void setPublishedDate(LocalDate publishedDate) { this.publishedDate = publishedDate; }

    public Integer getPages() { return pages; }
    public void setPages(Integer pages) { this.pages = pages; }

    /**
     * A book with a publication date in the future is scheduled: it is listed as
     * "Coming soon" and can't be bought until that day.
     */
    public boolean isReleased(Clock clock) {
        return publishedDate == null || !publishedDate.isAfter(LocalDate.now(clock));
    }

    /** For templates: released as of today. */
    public boolean isReleased() {
        return isReleased(Clock.systemDefaultZone());
    }

    /** For templates: can be added to a cart right now. */
    public boolean isAvailable() {
        return quantity > 0 && isReleased();
    }

    public AuthorProfile getAuthor() { return author; }
    public void setAuthor(AuthorProfile author) { this.author = author; }

    public PublisherProfile getPublisher() { return publisher; }
    public void setPublisher(PublisherProfile publisher) { this.publisher = publisher; }
}
