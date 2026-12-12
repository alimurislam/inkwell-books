package com.inkwell.bookshop;

import com.inkwell.bookshop.model.Book;
import com.inkwell.bookshop.model.User;
import com.inkwell.bookshop.repository.UserRepository;
import com.inkwell.bookshop.security.AppUserDetails;
import com.inkwell.bookshop.service.CartService;
import com.inkwell.bookshop.support.TestData;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.context.annotation.Import;
import org.springframework.mock.web.MockHttpSession;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.request.RequestPostProcessor;

import static org.assertj.core.api.Assertions.assertThat;
import static org.hamcrest.Matchers.containsString;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.csrf;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.user;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

/**
 * Security rules and page rendering. Every page is rendered for real, so a broken
 * template expression fails here instead of in the browser.
 */
@SpringBootTest
@AutoConfigureMockMvc
@Import(TestData.class)
class WebTests {

    @Autowired MockMvc mvc;
    @Autowired TestData data;
    @Autowired UserRepository userRepository;
    @Autowired CartService cartService;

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
        book = data.book(author, publisher, "9.99", 4);
    }

    /** Signs the request in as this user, with the same principal the real login creates. */
    private RequestPostProcessor as(User u) {
        return user(AppUserDetails.from(userRepository.findByUsername(u.getUsername()).orElseThrow()));
    }

    // ---- Public pages ----

    @Test
    void publicPagesRender() throws Exception {
        for (String url : new String[]{"/", "/about", "/help", "/books", "/books?q=Book&sort=price-desc&page=99",
                "/books?inStock=true&min=abc&max=5&sort=newest", "/books?min=20&max=5", "/login", "/register"}) {
            mvc.perform(get(url)).andExpect(status().isOk());
        }
        mvc.perform(get("/books/{id}", book.getId()))
                .andExpect(status().isOk())
                .andExpect(content().string(containsString(book.getTitle())));
    }

    @Test
    void formFieldsAppearOnce() throws Exception {
        String html = mvc.perform(get("/register")).andReturn().getResponse().getContentAsString();
        for (String field : new String[]{"username", "name", "password", "companyName", "address", "phone"}) {
            assertThat(html.split("name=\"" + field + "\"", -1).length - 1).as(field).isEqualTo(1);
        }
    }

    @Test
    void unknownBookIs404() throws Exception {
        mvc.perform(get("/books/{id}", 999_999)).andExpect(status().isNotFound());
    }

    @Test
    void securityHeadersAreSent() throws Exception {
        mvc.perform(get("/"))
                .andExpect(header().string("Content-Security-Policy", containsString("script-src 'self'")))
                .andExpect(header().string("Referrer-Policy", "strict-origin-when-cross-origin"));
    }

    // ---- Access rules ----

    @Test
    void signedOutUsersAreSentToLogin() throws Exception {
        for (String url : new String[]{"/dashboard", "/customer/cart", "/author/books", "/admin/users"}) {
            mvc.perform(get(url)).andExpect(status().is3xxRedirection()).andExpect(redirectedUrlPattern("**/login"));
        }
    }

    @Test
    void rolesOnlyReachTheirOwnArea() throws Exception {
        mvc.perform(get("/admin/users").with(as(customer))).andExpect(status().isForbidden());
        mvc.perform(get("/author/books").with(as(publisher))).andExpect(status().isForbidden());
        mvc.perform(get("/customer/cart").with(as(author))).andExpect(status().isForbidden());
    }

    @Test
    void formsNeedACsrfToken() throws Exception {
        mvc.perform(post("/customer/cart/add/{id}", book.getId()).with(as(customer))).andExpect(status().isForbidden());
    }

    // ---- Registration ----

    @Test
    void registrationCreatesAnAccount() throws Exception {
        mvc.perform(post("/register").with(csrf())
                        .param("username", "new.reader-1")
                        .param("name", "New Reader")
                        .param("password", "password123")
                        .param("roleType", "customer"))
                .andExpect(status().is3xxRedirection())
                .andExpect(redirectedUrl("/login"));
        assertThat(userRepository.existsByUsername("new.reader-1")).isTrue();
    }

    @Test
    void invalidRegistrationShowsErrorsOnTheForm() throws Exception {
        mvc.perform(post("/register").with(csrf())
                        .param("username", "x")
                        .param("name", "")
                        .param("password", "short")
                        .param("roleType", "admin"))
                .andExpect(status().isOk())
                .andExpect(model().attributeHasFieldErrors("form", "username", "name", "password", "roleType"));
    }

    // ---- Signed-in pages render ----

    @Test
    void customerPagesRender() throws Exception {
        cartService.add(customer.getId(), book.getId());
        for (String url : new String[]{"/customer/dashboard", "/customer/cart", "/customer/library", "/customer/profile", "/books", "/books/" + book.getId()}) {
            mvc.perform(get(url).with(as(customer))).andExpect(status().isOk());
        }
    }

    @Test
    void addToCartReturnsToTheSamePageOnly() throws Exception {
        mvc.perform(post("/customer/cart/add/{id}", book.getId()).with(as(customer)).with(csrf())
                        .param("returnTo", "/books?page=1"))
                .andExpect(redirectedUrl("/books?page=1"));
        mvc.perform(post("/customer/cart/add/{id}", book.getId()).with(as(customer)).with(csrf())
                        .param("returnTo", "//evil.example"))
                .andExpect(redirectedUrl("/books/" + book.getId()));
    }

    @Test
    void helpIsPublicAndLinkedFromTheFooter() throws Exception {
        mvc.perform(get("/help")).andExpect(status().isOk())
                .andExpect(content().string(containsString("How do I buy a book?")));
        mvc.perform(get("/")).andExpect(content().string(containsString("href=\"/help\"")));
    }

    @Test
    void searchResultsRepeatTheQueryAndKeepFiltersInPageLinks() throws Exception {
        mvc.perform(get("/books").param("q", book.getTitle()).param("inStock", "true"))
                .andExpect(content().string(containsString("matching")))
                .andExpect(content().string(containsString(book.getTitle())))
                .andExpect(content().string(containsString("Clear all")));
    }

    @Test
    void removingFromTheCartOffersUndo() throws Exception {
        cartService.add(customer.getId(), book.getId());
        cartService.add(customer.getId(), book.getId());
        Long itemId = cartService.items(customer.getId()).get(0).getId();

        mvc.perform(post("/customer/cart/items/{id}/remove", itemId).with(as(customer)).with(csrf()))
                .andExpect(redirectedUrl("/customer/cart"))
                .andExpect(flash().attribute("undoUrl", "/customer/cart/restore/" + book.getId()))
                .andExpect(flash().attribute("undoQuantity", 2));
        assertThat(cartService.count(customer.getId())).isZero();

        mvc.perform(post("/customer/cart/restore/{id}", book.getId()).param("quantity", "2").with(as(customer)).with(csrf()))
                .andExpect(redirectedUrl("/customer/cart"));
        assertThat(cartService.count(customer.getId())).isEqualTo(2);
    }

    @Test
    void libraryShowsCopiesOfOneBookTogether() throws Exception {
        cartService.add(customer.getId(), book.getId());
        cartService.add(customer.getId(), book.getId());
        mvc.perform(post("/customer/checkout").with(as(customer)).with(csrf()));
        mvc.perform(get("/customer/library").with(as(customer)))
                .andExpect(status().isOk())
                .andExpect(content().string(containsString("2 copies")))
                .andExpect(content().string(containsString("Remove a copy")));
    }

    @Test
    void dashboardShowsRecentlyViewedBooks() throws Exception {
        MockHttpSession session = new MockHttpSession();
        mvc.perform(get("/books/{id}", book.getId()).with(as(customer)).session(session)).andExpect(status().isOk());
        mvc.perform(get("/customer/dashboard").with(as(customer)).session(session))
                .andExpect(content().string(containsString("Recently viewed")))
                .andExpect(content().string(containsString(book.getTitle())));
    }

    @Test
    void ownersWithNoBooksSeeAGettingStartedGuide() throws Exception {
        User newAuthor = data.user("author");
        mvc.perform(get("/author/dashboard").with(as(newAuthor)))
                .andExpect(content().string(containsString("Publish your first book in three steps")));
    }

    @Test
    void checkoutFromTheCartPage() throws Exception {
        cartService.add(customer.getId(), book.getId());
        mvc.perform(post("/customer/checkout").with(as(customer)).with(csrf()))
                .andExpect(redirectedUrlPattern("/customer/orders/*"));
        assertThat(cartService.count(customer.getId())).isZero();
    }

    @Test
    void authorAndPublisherPagesRender() throws Exception {
        for (String area : new String[]{"author", "publisher"}) {
            User owner = area.equals("author") ? author : publisher;
            for (String path : new String[]{"/dashboard", "/books", "/books/new", "/books/" + book.getId() + "/edit", "/profile"}) {
                mvc.perform(get("/" + area + path).with(as(owner))).andExpect(status().isOk());
            }
        }
    }

    @Test
    void ownersCannotEditOtherPeoplesBooks() throws Exception {
        User otherAuthor = data.user("author");
        mvc.perform(get("/author/books/{id}/edit", book.getId()).with(as(otherAuthor))).andExpect(status().isNotFound());
    }

    @Test
    void invalidBookFormShowsErrors() throws Exception {
        mvc.perform(post("/author/books/new").with(as(author)).with(csrf())
                        .param("title", "")
                        .param("price", "-1")
                        .param("quantity", "")
                        .param("otherPartyId", ""))
                .andExpect(status().isOk())
                .andExpect(model().attributeHasFieldErrors("form", "title", "price", "quantity", "otherPartyId"));
    }

    @Test
    void adminPagesRender() throws Exception {
        for (String url : new String[]{"/admin/dashboard", "/admin/users", "/admin/users/new",
                "/admin/users/" + customer.getId() + "/edit", "/admin/users/" + admin.getId() + "/edit", "/admin/books"}) {
            mvc.perform(get(url).with(as(admin))).andExpect(status().isOk());
        }
    }

    @Test
    void dashboardSendsEachRoleHome() throws Exception {
        mvc.perform(get("/dashboard").with(as(customer))).andExpect(redirectedUrl("/customer/dashboard"));
        mvc.perform(get("/dashboard").with(as(author))).andExpect(redirectedUrl("/author/dashboard"));
        mvc.perform(get("/dashboard").with(as(publisher))).andExpect(redirectedUrl("/publisher/dashboard"));
        mvc.perform(get("/dashboard").with(as(admin))).andExpect(redirectedUrl("/admin/dashboard"));
    }
}
