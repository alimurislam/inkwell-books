package com.inkwell.bookshop;

import com.inkwell.bookshop.dto.BookForm;
import com.inkwell.bookshop.dto.ProfileForm;
import com.inkwell.bookshop.dto.SalesSummary;
import com.inkwell.bookshop.model.Book;
import com.inkwell.bookshop.model.BookOrder;
import com.inkwell.bookshop.model.ReadingProgress;
import com.inkwell.bookshop.model.ReadingProgress.Status;
import com.inkwell.bookshop.model.User;
import com.inkwell.bookshop.repository.BookRepository;
import com.inkwell.bookshop.repository.UserRepository;
import com.inkwell.bookshop.security.AppUserDetails;
import com.inkwell.bookshop.service.AccountService;
import com.inkwell.bookshop.service.BookManagementService;
import com.inkwell.bookshop.service.BookManagementService.Owner;
import com.inkwell.bookshop.service.BookService;
import com.inkwell.bookshop.service.BookService.CatalogFilter;
import com.inkwell.bookshop.service.BusinessException;
import com.inkwell.bookshop.service.CartService;
import com.inkwell.bookshop.service.CheckoutService;
import com.inkwell.bookshop.service.LibraryService;
import com.inkwell.bookshop.service.NotFoundException;
import com.inkwell.bookshop.service.OrderService;
import com.inkwell.bookshop.service.PasswordResetService;
import com.inkwell.bookshop.service.ReadingService;
import com.inkwell.bookshop.service.RecommendationService;
import com.inkwell.bookshop.service.SalesService;
import com.inkwell.bookshop.service.UserService;
import com.inkwell.bookshop.support.TestData;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.context.annotation.Import;
import org.springframework.data.domain.PageRequest;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.request.RequestPostProcessor;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.hamcrest.Matchers.containsString;
import static org.hamcrest.Matchers.not;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.csrf;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.user;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

/**
 * The store features added on top of the basic shop: orders and receipts, Buy now, sales
 * figures, scheduled books, reading progress, recommendations, author pages, user search
 * and forgotten-password requests.
 */
@SpringBootTest
@AutoConfigureMockMvc
@Import(TestData.class)
class FeatureTests {

    @Autowired MockMvc mvc;
    @Autowired TestData data;
    @Autowired UserRepository userRepository;
    @Autowired BookRepository bookRepository;
    @Autowired BookManagementService bookManagement;
    @Autowired BookService bookService;
    @Autowired CartService cartService;
    @Autowired CheckoutService checkoutService;
    @Autowired LibraryService libraryService;
    @Autowired OrderService orderService;
    @Autowired SalesService salesService;
    @Autowired ReadingService readingService;
    @Autowired RecommendationService recommendationService;
    @Autowired PasswordResetService passwordResetService;
    @Autowired AccountService accountService;
    @Autowired UserService userService;

    User author;
    User publisher;
    User customer;
    User admin;
    Book book;

    @BeforeEach
    void setUp() {
        author = data.user("author");
        publisher = data.user("publisher");
        customer = data.user("customer");
        admin = data.user("admin");
        book = data.book(author, publisher, "10.00", 5);
    }

    private RequestPostProcessor as(User u) {
        return user(AppUserDetails.from(userRepository.findByUsername(u.getUsername()).orElseThrow()));
    }

    /** A book with a page count and an optional publication date. */
    private Book book(LocalDate published, Integer pages, int stock) {
        BookForm form = new BookForm();
        form.setTitle("Book " + UUID.randomUUID().toString().substring(0, 8));
        form.setPrice(new BigDecimal("12.50"));
        form.setQuantity(stock);
        form.setPublishedDate(published);
        form.setPages(pages);
        form.setOtherPartyId(publisher.getId());
        return bookManagement.create(Owner.AUTHOR, author.getId(), form);
    }

    // ---- Orders ----

    @Test
    void checkoutCreatesAnOrderWithReceiptLines() {
        cartService.add(customer.getId(), book.getId(), 2);

        BookOrder order = checkoutService.checkout(customer.getId());

        assertThat(order.getNumber()).matches("IR-\\d{6}");
        assertThat(order.getTotal()).isEqualByComparingTo("20.00");
        assertThat(order.getCopies()).isEqualTo(2);
        BookOrder saved = orderService.orderOf(customer.getId(), order.getId());
        assertThat(saved.getItems()).singleElement().satisfies(item -> {
            assertThat(item.getTitle()).isEqualTo(book.getTitle());
            assertThat(item.getQuantity()).isEqualTo(2);
            assertThat(item.getUnitPrice()).isEqualByComparingTo("10.00");
        });
        assertThat(orderService.ordersOf(customer.getId())).extracting(BookOrder::getId).containsExactly(order.getId());
        assertThat(libraryService.entries(customer.getId())).singleElement()
                .satisfies(e -> assertThat(e.copies()).isEqualTo(2));
    }

    @Test
    void customersCannotSeeOtherCustomersOrders() {
        BookOrder order = checkoutService.buyNow(customer.getId(), book.getId());
        User other = data.user("customer");
        assertThatThrownBy(() -> orderService.orderOf(other.getId(), order.getId())).isInstanceOf(NotFoundException.class);
    }

    @Test
    void buyNowBuysOneCopyAndLeavesTheCartAlone() {
        Book other = data.book(author, publisher, "4.00", 3);
        cartService.add(customer.getId(), other.getId());

        BookOrder order = checkoutService.buyNow(customer.getId(), book.getId());

        assertThat(order.getCopies()).isEqualTo(1);
        assertThat(order.getTotal()).isEqualByComparingTo("10.00");
        assertThat(cartService.count(customer.getId())).isEqualTo(1);
        assertThat(bookRepository.findById(book.getId()).orElseThrow().getQuantity()).isEqualTo(4);
    }

    @Test
    void anOrderedBookCannotBeDeletedEvenAfterItLeavesTheLibrary() {
        checkoutService.buyNow(customer.getId(), book.getId());
        Long copyId = libraryService.entries(customer.getId()).get(0).copyId();
        libraryService.remove(customer.getId(), copyId);

        assertThatThrownBy(() -> bookService.delete(book.getId())).isInstanceOf(BusinessException.class);
    }

    // ---- Scheduled books ----

    @Test
    void scheduledBooksAreListedButCannotBeBoughtYet() {
        Book coming = book(LocalDate.now().plusDays(30), null, 10);

        assertThat(coming.isReleased()).isFalse();
        assertThatThrownBy(() -> cartService.add(customer.getId(), coming.getId())).isInstanceOf(BusinessException.class);
        assertThatThrownBy(() -> checkoutService.buyNow(customer.getId(), coming.getId())).isInstanceOf(BusinessException.class);

        CatalogFilter all = new CatalogFilter(coming.getTitle(), false, null, null);
        CatalogFilter available = new CatalogFilter(coming.getTitle(), true, null, null);
        assertThat(bookService.browse(all, PageRequest.of(0, 10)).getContent()).extracting(Book::getId).contains(coming.getId());
        assertThat(bookService.browse(available, PageRequest.of(0, 10)).getContent()).isEmpty();
    }

    // ---- Sales ----

    @Test
    void salesCountCopiesRevenueAndReadersPerOwner() {
        Book second = data.book(author, publisher, "5.00", 5);
        cartService.add(customer.getId(), book.getId(), 2);
        cartService.add(customer.getId(), second.getId());
        checkoutService.checkout(customer.getId());
        User other = data.user("customer");
        checkoutService.buyNow(other.getId(), book.getId());

        SalesSummary sales = salesService.salesOf(Owner.AUTHOR, author.getId());

        assertThat(sales.copies()).isEqualTo(4);
        assertThat(sales.revenue()).isEqualByComparingTo("35.00");
        assertThat(sales.readers()).isEqualTo(2);
        assertThat(sales.of(book.getId()).copies()).isEqualTo(3);
        assertThat(sales.of(9_999_999L).copies()).isZero();
        assertThat(salesService.salesOf(Owner.PUBLISHER, publisher.getId()).copies()).isEqualTo(4);
        assertThat(salesService.roster(Owner.PUBLISHER, bookService.byPublisher(publisher.getId())))
                .singleElement().satisfies(r -> {
                    assertThat(r.id()).isEqualTo(author.getId());
                    assertThat(r.books()).isEqualTo(2);
                });

        // Sales come from orders: a customer removing a copy from their library doesn't undo the sale
        Long copyId = libraryService.entries(other.getId()).get(0).copyId();
        libraryService.remove(other.getId(), copyId);
        assertThat(salesService.salesOf(Owner.AUTHOR, author.getId()).copies()).isEqualTo(4);
    }

    // ---- Reading progress and recommendations ----

    @Test
    void readingProgressOnlyForOwnedBooksAndWithinThePageCount() {
        Book novel = book(null, 200, 5);
        assertThatThrownBy(() -> readingService.update(customer.getId(), novel.getId(), Status.READING, 10))
                .isInstanceOf(BusinessException.class);

        checkoutService.buyNow(customer.getId(), novel.getId());
        ReadingProgress started = readingService.update(customer.getId(), novel.getId(), Status.NOT_STARTED, 50);
        assertThat(started.getStatus()).isEqualTo(Status.READING);
        assertThat(started.getPercent()).isEqualTo(25);
        assertThat(readingService.currentlyReading(customer.getId(), 3)).extracting(p -> p.getBook().getId())
                .containsExactly(novel.getId());

        assertThatThrownBy(() -> readingService.update(customer.getId(), novel.getId(), Status.READING, 201))
                .isInstanceOf(BusinessException.class);

        ReadingProgress done = readingService.update(customer.getId(), novel.getId(), Status.FINISHED, 0);
        assertThat(done.getCurrentPage()).isEqualTo(200);
        assertThat(done.getPercent()).isEqualTo(100);
        assertThat(readingService.progressOf(customer.getId())).containsOnlyKeys(novel.getId());
        assertThat(readingService.currentlyReading(customer.getId(), 3)).isEmpty();
    }

    @Test
    void recommendationsPreferTheCustomersAuthorsAndSkipOwnedBooks() {
        Book next = data.book(author, publisher, "3.00", 2);
        checkoutService.buyNow(customer.getId(), book.getId());

        assertThat(recommendationService.forCustomer(customer.getId(), 4))
                .extracting(Book::getId)
                .startsWith(next.getId())
                .doesNotContain(book.getId());
    }

    // ---- Accounts ----

    @Test
    void authorsCanWriteABio() {
        ProfileForm form = accountService.profileFormFor(author.getId());
        form.setBio("  Writes about the sea.  ");
        accountService.updateOwnProfile(author.getId(), form);

        assertThat(accountService.profileFormFor(author.getId()).getBio()).isEqualTo("Writes about the sea.");
    }

    @Test
    void forgottenPasswordRequestsCloseWhenThePasswordChanges() {
        passwordResetService.request("nobody-" + UUID.randomUUID(), null); // unknown: silently ignored
        passwordResetService.request(customer.getUsername(), "Call me");
        assertThat(passwordResetService.openFor(customer.getId())).isNotNull()
                .satisfies(r -> assertThat(r.getNote()).isEqualTo("Call me"));

        ProfileForm form = accountService.profileFormFor(customer.getId());
        form.setNewPassword("a-new-password");
        accountService.updateOwnProfile(customer.getId(), form);

        assertThat(passwordResetService.openFor(customer.getId())).isNull();
    }

    @Test
    void adminsCanSearchUsersByNameAndRole() {
        assertThat(userService.search(customer.getUsername(), null)).extracting(User::getId).containsExactly(customer.getId());
        assertThat(userService.search(customer.getUsername(), "author")).isEmpty();
        assertThat(userService.search("", "publisher")).extracting(User::getId).contains(publisher.getId())
                .doesNotContain(customer.getId());
    }

    // ---- Pages ----

    @Test
    void checkoutShowsTheReceiptAndOrderHistory() throws Exception {
        BookOrder order = checkoutService.buyNow(customer.getId(), book.getId());

        mvc.perform(get("/customer/orders").with(as(customer)))
                .andExpect(status().isOk())
                .andExpect(content().string(containsString(order.getNumber())));
        mvc.perform(get("/customer/orders/{id}", order.getId()).with(as(customer)))
                .andExpect(status().isOk())
                .andExpect(content().string(containsString("Print receipt")))
                .andExpect(content().string(containsString(book.getTitle())));
        User other = data.user("customer");
        mvc.perform(get("/customer/orders/{id}", order.getId()).with(as(other))).andExpect(status().isNotFound());
    }

    @Test
    void buyNowFromTheBookPage() throws Exception {
        mvc.perform(get("/books/{id}", book.getId()).with(as(customer)))
                .andExpect(content().string(containsString("Buy now")));
        mvc.perform(post("/customer/buy/{id}", book.getId()).with(as(customer)).with(csrf()))
                .andExpect(status().is3xxRedirection())
                .andExpect(redirectedUrlPattern("/customer/orders/*"));
        assertThat(libraryService.ownedBookIds(customer.getId())).contains(book.getId());
    }

    @Test
    void scheduledBooksShowComingSoonInsteadOfBuyButtons() throws Exception {
        Book coming = book(LocalDate.now().plusDays(10), null, 10);
        mvc.perform(get("/books/{id}", coming.getId()).with(as(customer)))
                .andExpect(status().isOk())
                .andExpect(content().string(containsString("comes out on")))
                .andExpect(content().string(not(containsString("Buy now"))));
    }

    @Test
    void authorAndPublisherPagesArePublic() throws Exception {
        ProfileForm form = accountService.profileFormFor(author.getId());
        form.setBio("Born by the sea.");
        accountService.updateOwnProfile(author.getId(), form);

        mvc.perform(get("/authors/{id}", author.getId()))
                .andExpect(status().isOk())
                .andExpect(content().string(containsString("Born by the sea.")))
                .andExpect(content().string(containsString(book.getTitle())));
        mvc.perform(get("/publishers/{id}", publisher.getId()))
                .andExpect(status().isOk())
                .andExpect(content().string(containsString(author.getName())));
        mvc.perform(get("/books/{id}", book.getId()))
                .andExpect(content().string(containsString("Born by the sea.")));
        mvc.perform(get("/authors/{id}", 9_999_999L)).andExpect(status().isNotFound());
    }

    @Test
    void dashboardsShowSalesReadingAndRecommendations() throws Exception {
        Book novel = book(null, 100, 5);
        checkoutService.buyNow(customer.getId(), novel.getId());
        readingService.update(customer.getId(), novel.getId(), Status.READING, 30);

        mvc.perform(get("/author/dashboard").with(as(author)))
                .andExpect(status().isOk())
                .andExpect(content().string(containsString("Copies sold")))
                .andExpect(content().string(containsString("Your publishers")));
        mvc.perform(get("/publisher/dashboard").with(as(publisher)))
                .andExpect(status().isOk())
                .andExpect(content().string(containsString("Your authors")));
        mvc.perform(get("/customer/dashboard").with(as(customer)))
                .andExpect(status().isOk())
                .andExpect(content().string(containsString("Continue reading")))
                .andExpect(content().string(containsString("Recommended for you")));
        mvc.perform(get("/customer/library").with(as(customer)))
                .andExpect(status().isOk())
                .andExpect(content().string(containsString("30% · page 30 of 100")));
    }

    @Test
    void savingProgressFromTheLibrary() throws Exception {
        Book novel = book(null, 300, 5);
        checkoutService.buyNow(customer.getId(), novel.getId());

        mvc.perform(post("/customer/library/{id}/progress", novel.getId()).with(as(customer)).with(csrf())
                        .param("status", "READING").param("page", "120"))
                .andExpect(redirectedUrl("/customer/library#book-" + novel.getId()))
                .andExpect(flash().attribute("message", containsString("page 120")));
        assertThat(readingService.progressOf(customer.getId()).get(novel.getId()).getCurrentPage()).isEqualTo(120);
    }

    @Test
    void adminPagesShowOrdersStockAndPasswordRequests() throws Exception {
        BookOrder order = checkoutService.buyNow(customer.getId(), book.getId());
        passwordResetService.request(customer.getUsername(), null);

        mvc.perform(get("/admin/dashboard").with(as(admin)))
                .andExpect(status().isOk())
                .andExpect(content().string(containsString("Sales revenue")))
                .andExpect(content().string(containsString("Set new password")));
        mvc.perform(get("/admin/orders").with(as(admin)))
                .andExpect(status().isOk())
                .andExpect(content().string(containsString(order.getNumber())));
        mvc.perform(get("/admin/orders/{id}", order.getId()).with(as(admin))).andExpect(status().isOk());
        mvc.perform(get("/admin/orders").with(as(customer))).andExpect(status().isForbidden());
        mvc.perform(get("/admin/users").param("q", customer.getUsername()).param("role", "customer").with(as(admin)))
                .andExpect(status().isOk())
                .andExpect(content().string(containsString(customer.getUsername())))
                .andExpect(content().string(not(containsString(publisher.getUsername()))));
        mvc.perform(get("/admin/users/{id}/edit", customer.getId()).with(as(admin)))
                .andExpect(content().string(containsString("forgot their password")));
        mvc.perform(post("/admin/password-requests/{id}/dismiss", customer.getId()).with(as(admin)).with(csrf()))
                .andExpect(redirectedUrl("/admin/dashboard"));
        assertThat(passwordResetService.openFor(customer.getId())).isNull();
    }

    @Test
    void soldBooksShowANoteInsteadOfADeleteButton() throws Exception {
        Book unsold = data.book(author, publisher, "2.00", 1);
        checkoutService.buyNow(customer.getId(), book.getId());

        String html = mvc.perform(get("/author/books").with(as(author))).andReturn().getResponse().getContentAsString();
        assertThat(html).contains("Sold · can't delete")
                .contains("/author/books/" + unsold.getId() + "/delete")
                .doesNotContain("/author/books/" + book.getId() + "/delete");
        mvc.perform(get("/admin/books").with(as(admin)))
                .andExpect(content().string(not(containsString("/admin/books/" + book.getId() + "/delete"))));
    }

    @Test
    void keepMeSignedInSetsALongLivedCookie() throws Exception {
        mvc.perform(post("/login").with(csrf())
                        .param("username", customer.getUsername())
                        .param("password", "password123")
                        .param("remember-me", "true"))
                .andExpect(redirectedUrl("/dashboard"))
                .andExpect(cookie().exists("remember-me"))
                .andExpect(cookie().maxAge("remember-me", 14 * 24 * 60 * 60));
        mvc.perform(post("/login").with(csrf())
                        .param("username", customer.getUsername())
                        .param("password", "password123"))
                .andExpect(cookie().doesNotExist("remember-me"));
    }

    @Test
    void forgotPasswordAndRememberMeOnTheSignInPages() throws Exception {
        mvc.perform(get("/login"))
                .andExpect(content().string(containsString("name=\"remember-me\"")))
                .andExpect(content().string(containsString("Forgot password?")));
        mvc.perform(get("/forgot-password")).andExpect(status().isOk());
        // Same answer for real and unknown usernames
        for (String name : new String[]{customer.getUsername(), "nobody-" + UUID.randomUUID()}) {
            mvc.perform(post("/forgot-password").with(csrf()).param("username", name))
                    .andExpect(redirectedUrl("/login"))
                    .andExpect(flash().attribute("message", containsString("If that account exists")));
        }
        assertThat(passwordResetService.openFor(customer.getId())).isNotNull();
    }
}
