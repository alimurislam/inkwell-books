package com.inkwell.bookshop.dto;

import com.inkwell.bookshop.model.Book;
import jakarta.validation.constraints.DecimalMin;
import jakarta.validation.constraints.Digits;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;
import org.springframework.format.annotation.DateTimeFormat;

import java.math.BigDecimal;
import java.time.LocalDate;

/**
 * Add/edit book form for authors and publishers. otherPartyId is the publisher when an
 * author fills it in, and the author when a publisher does.
 */
public class BookForm {

    @NotBlank(message = "Enter a title.")
    @Size(max = 255, message = "Title can be at most 255 characters.")
    private String title;

    @Size(max = 5000, message = "Description can be at most 5000 characters.")
    private String description;

    // Bean Validation messages go through MessageFormat, which drops apostrophes: avoid them here.
    @NotNull(message = "Enter a price.")
    @DecimalMin(value = "0.00", message = "Price cannot be negative.")
    @Digits(integer = 8, fraction = 2, message = "Use a price like 19.99.")
    private BigDecimal price;

    @NotNull(message = "Enter the number of copies in stock.")
    @Min(value = 0, message = "Stock cannot be negative.")
    @Max(value = 1_000_000, message = "Stock can be at most 1,000,000.")
    private Integer quantity;

    // From <input type="date">; empty means "today" when adding and "unchanged" when editing
    @DateTimeFormat(iso = DateTimeFormat.ISO.DATE)
    private LocalDate publishedDate;

    // Optional page count, used for readers' progress
    @Min(value = 1, message = "Pages must be at least 1.")
    @Max(value = 100_000, message = "Pages can be at most 100,000.")
    private Integer pages;

    @NotNull(message = "Choose a name from the list.")
    private Long otherPartyId;

    public static BookForm from(Book book, Long otherPartyId) {
        BookForm form = new BookForm();
        form.title = book.getTitle();
        form.description = book.getDescription();
        form.price = book.getPrice();
        form.quantity = book.getQuantity();
        form.publishedDate = book.getPublishedDate();
        form.pages = book.getPages();
        form.otherPartyId = otherPartyId;
        return form;
    }

    public String getTitle() { return title; }
    public void setTitle(String title) { this.title = title == null ? null : title.trim(); }

    public String getDescription() { return description; }
    public void setDescription(String description) { this.description = description; }

    public BigDecimal getPrice() { return price; }
    public void setPrice(BigDecimal price) { this.price = price; }

    public Integer getQuantity() { return quantity; }
    public void setQuantity(Integer quantity) { this.quantity = quantity; }

    public LocalDate getPublishedDate() { return publishedDate; }
    public void setPublishedDate(LocalDate publishedDate) { this.publishedDate = publishedDate; }

    public Integer getPages() { return pages; }
    public void setPages(Integer pages) { this.pages = pages; }

    public Long getOtherPartyId() { return otherPartyId; }
    public void setOtherPartyId(Long otherPartyId) { this.otherPartyId = otherPartyId; }
}
