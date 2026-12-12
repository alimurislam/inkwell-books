package com.inkwell.bookshop;

import com.inkwell.bookshop.dto.RegistrationForm;
import com.inkwell.bookshop.model.Book;
import com.inkwell.bookshop.model.CartItem;
import com.inkwell.bookshop.model.MyBook;
import com.inkwell.bookshop.model.User;
import com.inkwell.bookshop.repository.BookRepository;
import com.inkwell.bookshop.service.AccountService;
import com.inkwell.bookshop.dto.LibraryEntry;
import com.inkwell.bookshop.dto.RemovedCartItem;
import com.inkwell.bookshop.service.BookService;
import com.inkwell.bookshop.service.BookService.CatalogFilter;
import com.inkwell.bookshop.service.BusinessException;
import com.inkwell.bookshop.service.CartService;
import com.inkwell.bookshop.service.CheckoutService;
import com.inkwell.bookshop.service.LibraryService;
import com.inkwell.bookshop.support.TestData;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.context.annotation.Import;
import org.springframework.data.domain.PageRequest;

import java.math.BigDecimal;
import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

/** Business rules, run through the real services and an in-memory database. */
@SpringBootTest
@Import(TestData.class)
class ShopFlowTests {

    @Autowired TestData data;
    @Autowired AccountService accountService;
    @Autowired CartService cartService;
    @Autowired CheckoutService checkoutService;
    @Autowired LibraryService libraryService;
    @Autowired BookRepository bookRepository;
    @Autowired BookService bookService;

    User author;
    User publisher;
    User customer;

    @BeforeEach
    void setUp() {
        author = data.user("author");
        publisher = data.user("publisher");
        customer = data.user("customer");
    }

    @Test
    void selfRegistrationCannotCreateAnAdmin() {
        RegistrationForm form = TestData.form("admin");
        assertThatThrownBy(() -> accountService.register(form)).isInstanceOf(BusinessException.class);
    }

    @Test
    void publishersNeedACompanyName() {
        RegistrationForm form = TestData.form("publisher");
        form.setCompanyName(" ");
        assertThatThrownBy(() -> accountService.register(form)).isInstanceOf(BusinessException.class);
    }

    @Test
    void usernamesAreUnique() {
        RegistrationForm form = TestData.form("customer");
        form.setUsername(customer.getUsername());
        assertThatThrownBy(() -> accountService.register(form)).isInstanceOf(BusinessException.class);
    }

    @Test
    void checkoutMovesCartToLibraryAndTakesStock() {
        Book book = data.book(author, publisher, "12.50", 5);
        cartService.add(customer.getId(), book.getId());
        cartService.add(customer.getId(), book.getId());
        assertThat(cartService.count(customer.getId())).isEqualTo(2);

        int copies = checkoutService.checkout(customer.getId()).getCopies();

        assertThat(copies).isEqualTo(2);
        assertThat(cartService.items(customer.getId())).isEmpty();
        assertThat(bookRepository.findById(book.getId()).orElseThrow().getQuantity()).isEqualTo(3);
        List<MyBook> library = libraryService.library(customer.getId());
        assertThat(library).hasSize(2);
        assertThat(library).allSatisfy(mb -> assertThat(mb.getPricePaid()).isEqualByComparingTo("12.50"));
    }

    @Test
    void failedCheckoutChangesNothing() {
        Book plenty = data.book(author, publisher, "10.00", 5);
        Book scarce = data.book(author, publisher, "20.00", 1);
        cartService.add(customer.getId(), plenty.getId());
        cartService.add(customer.getId(), scarce.getId());

        // Someone else buys the last copy after it went into this cart
        Book sold = bookRepository.findById(scarce.getId()).orElseThrow();
        sold.setQuantity(0);
        bookRepository.save(sold);

        assertThatThrownBy(() -> checkoutService.checkout(customer.getId())).isInstanceOf(BusinessException.class);

        assertThat(bookRepository.findById(plenty.getId()).orElseThrow().getQuantity()).isEqualTo(5);
        assertThat(cartService.items(customer.getId())).hasSize(2);
        assertThat(libraryService.count(customer.getId())).isZero();
    }

    @Test
    void cannotAddMoreThanInStock() {
        Book book = data.book(author, publisher, "5.00", 1);
        cartService.add(customer.getId(), book.getId());
        assertThatThrownBy(() -> cartService.add(customer.getId(), book.getId())).isInstanceOf(BusinessException.class);
    }

    @Test
    void customersCannotTouchSomeoneElsesCart() {
        Book book = data.book(author, publisher, "5.00", 3);
        cartService.add(customer.getId(), book.getId());
        CartItem item = cartService.items(customer.getId()).get(0);
        User other = data.user("customer");

        assertThatThrownBy(() -> cartService.updateQuantity(other.getId(), item.getId(), 2)).isInstanceOf(BusinessException.class);
        assertThatThrownBy(() -> cartService.remove(other.getId(), item.getId())).isInstanceOf(BusinessException.class);
        assertThat(cartService.items(customer.getId())).hasSize(1);
    }

    @Test
    void aRemovedCartItemCanBePutBack() {
        Book book = data.book(author, publisher, "5.00", 3);
        cartService.add(customer.getId(), book.getId());
        cartService.add(customer.getId(), book.getId());
        CartItem item = cartService.items(customer.getId()).get(0);

        RemovedCartItem removed = cartService.remove(customer.getId(), item.getId());
        assertThat(removed.quantity()).isEqualTo(2);
        assertThat(cartService.items(customer.getId())).isEmpty();

        cartService.add(customer.getId(), removed.bookId(), removed.quantity());
        assertThat(cartService.count(customer.getId())).isEqualTo(2);
    }

    @Test
    void undoCannotPutBackMoreThanInStock() {
        Book book = data.book(author, publisher, "5.00", 1);
        assertThatThrownBy(() -> cartService.add(customer.getId(), book.getId(), 2)).isInstanceOf(BusinessException.class);
        assertThatThrownBy(() -> cartService.add(customer.getId(), book.getId(), 0)).isInstanceOf(BusinessException.class);
    }

    @Test
    void libraryListsEachBookOnceWithItsCopies() {
        Book twice = data.book(author, publisher, "8.00", 5);
        Book once = data.book(author, publisher, "4.00", 5);
        cartService.add(customer.getId(), twice.getId());
        cartService.add(customer.getId(), twice.getId());
        cartService.add(customer.getId(), once.getId());
        checkoutService.checkout(customer.getId());

        List<LibraryEntry> entries = libraryService.entries(customer.getId());
        assertThat(entries).hasSize(2);
        LibraryEntry entry = entries.stream().filter(e -> e.book().getId().equals(twice.getId())).findFirst().orElseThrow();
        assertThat(entry.copies()).isEqualTo(2);
        assertThat(entry.pricePaid()).isEqualByComparingTo("8.00");
        assertThat(libraryService.count(customer.getId())).isEqualTo(2);

        // Removing from a grouped entry takes away one copy, not the whole book
        assertThat(libraryService.remove(customer.getId(), entry.copyId())).isEqualTo(twice.getTitle());
        assertThat(libraryService.entries(customer.getId()))
                .filteredOn(e -> e.book().getId().equals(twice.getId()))
                .singleElement().extracting(LibraryEntry::copies).isEqualTo(1);
    }

    @Test
    void catalogueFiltersByStockAndPrice() {
        Book cheapSoldOut = data.book(author, publisher, "3.00", 0);
        Book dear = data.book(author, publisher, "50.00", 2);
        PageRequest page = PageRequest.of(0, 50);
        // Test books have unique titles, so searching a title isolates that one book

        assertThat(titles(new CatalogFilter(cheapSoldOut.getTitle(), true, null, null), page)).isEmpty();
        assertThat(titles(new CatalogFilter(dear.getTitle(), true, null, null), page)).containsExactly(dear.getTitle());
        assertThat(titles(new CatalogFilter(cheapSoldOut.getTitle(), false, new BigDecimal("10"), null), page)).isEmpty();
        assertThat(titles(new CatalogFilter(dear.getTitle(), false, new BigDecimal("10"), new BigDecimal("60")), page)).containsExactly(dear.getTitle());
        // A reversed range is swapped instead of matching nothing; negative limits are ignored
        assertThat(titles(new CatalogFilter(dear.getTitle(), false, new BigDecimal("60"), new BigDecimal("10")), page)).containsExactly(dear.getTitle());
        assertThat(new CatalogFilter("", false, new BigDecimal("-1"), null).minPrice()).isNull();
    }

    private List<String> titles(CatalogFilter filter, PageRequest page) {
        return bookService.browse(filter, page).map(Book::getTitle).getContent();
    }

    @Test
    void cartTotalUsesQuantities() {
        Book a = data.book(author, publisher, "10.00", 5);
        Book b = data.book(author, publisher, "2.25", 5);
        cartService.add(customer.getId(), a.getId());
        cartService.add(customer.getId(), b.getId());
        cartService.add(customer.getId(), b.getId());

        BigDecimal total = CartService.total(cartService.items(customer.getId()));
        assertThat(total).isEqualByComparingTo("14.50");
    }

    @Test
    void adminCannotDeleteThemselves() {
        User admin = data.user("admin");
        assertThatThrownBy(() -> accountService.deleteUser(admin.getId(), admin.getId())).isInstanceOf(BusinessException.class);
    }

    @Test
    void authorsWithBooksCannotBeDeleted() {
        data.book(author, publisher, "5.00", 1);
        User admin = data.user("admin");
        assertThatThrownBy(() -> accountService.deleteUser(author.getId(), admin.getId())).isInstanceOf(BusinessException.class);
    }
}
