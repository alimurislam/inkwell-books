package com.inkwell.bookshop.controller;

import com.inkwell.bookshop.model.Book;
import com.inkwell.bookshop.security.AppUserDetails;
import com.inkwell.bookshop.service.BookService;
import com.inkwell.bookshop.service.BookService.CatalogFilter;
import com.inkwell.bookshop.service.CartService;
import com.inkwell.bookshop.service.LibraryService;
import com.inkwell.bookshop.service.ProfileService;
import com.inkwell.bookshop.service.SalesService;
import com.inkwell.bookshop.service.BookManagementService.Owner;
import com.inkwell.bookshop.model.AuthorProfile;
import com.inkwell.bookshop.model.PublisherProfile;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Sort;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.util.UriComponentsBuilder;

import jakarta.servlet.http.HttpSession;
import java.math.BigDecimal;
import java.util.ArrayList;
import java.util.List;

import java.util.LinkedHashMap;
import java.util.Map;
import java.util.Set;

/** The public catalogue: browse, search and book details. Customers also see cart/library state. */
@Controller
public class CatalogController {

    static final int PAGE_SIZE = 12;

    /** Sort options shown in the dropdown, in display order. Anything else falls back to "title". */
    static final Map<String, Sort> SORTS = new LinkedHashMap<>();

    static {
        SORTS.put("title", Sort.by("title"));
        SORTS.put("newest", Sort.by(Sort.Direction.DESC, "publishedDate").and(Sort.by("title")));
        SORTS.put("price-asc", Sort.by("price").and(Sort.by("title")));
        SORTS.put("price-desc", Sort.by(Sort.Direction.DESC, "price").and(Sort.by("title")));
    }

    private final BookService bookService;
    private final CartService cartService;
    private final LibraryService libraryService;
    private final ProfileService profileService;
    private final SalesService salesService;

    public CatalogController(BookService bookService, CartService cartService, LibraryService libraryService,
                             ProfileService profileService, SalesService salesService) {
        this.profileService = profileService;
        this.salesService = salesService;
        this.bookService = bookService;
        this.cartService = cartService;
        this.libraryService = libraryService;
    }

    /** Session key for the ids of the books a customer looked at, newest first. */
    public static final String RECENTLY_VIEWED = "recentlyViewedBookIds";
    static final int RECENTLY_VIEWED_MAX = 4;

    @GetMapping("/books")
    public String browse(@RequestParam(defaultValue = "") String q,
                         @RequestParam(defaultValue = "title") String sort,
                         @RequestParam(defaultValue = "false") boolean inStock,
                         @RequestParam(required = false) String min,
                         @RequestParam(required = false) String max,
                         @RequestParam(defaultValue = "0") int page,
                         @AuthenticationPrincipal AppUserDetails me,
                         Model model) {
        String sortKey = SORTS.containsKey(sort) ? sort : "title";
        CatalogFilter filter = new CatalogFilter(q, inStock, parsePrice(min), parsePrice(max));
        Page<Book> books = bookService.browse(filter, PageRequest.of(Math.max(page, 0), PAGE_SIZE, SORTS.get(sortKey)));
        if (books.getContent().isEmpty() && books.getTotalPages() > 0) {
            // Page number past the end (e.g. after a search narrowed results): show the last page
            books = bookService.browse(filter, PageRequest.of(books.getTotalPages() - 1, PAGE_SIZE, SORTS.get(sortKey)));
        }
        model.addAttribute("books", books);
        model.addAttribute("q", filter.query());
        model.addAttribute("sort", sortKey);
        model.addAttribute("sortOptions", SORTS.keySet());
        model.addAttribute("inStock", filter.inStockOnly());
        model.addAttribute("min", plain(filter.minPrice()));
        model.addAttribute("max", plain(filter.maxPrice()));
        model.addAttribute("hasFilters", filter.hasFilters());
        model.addAttribute("isFiltered", !filter.isEmpty());
        // Pagination links keep the search, sort and filters; the template adds page=N
        model.addAttribute("pageUrl", catalogUrl(filter, sortKey));
        model.addAttribute("clearUrl", catalogUrl(CatalogFilter.NONE, sortKey));
        addCustomerState(me, model);
        return "catalog/browse";
    }

    @GetMapping("/books/{id}")
    public String details(@PathVariable Long id, @AuthenticationPrincipal AppUserDetails me,
                          HttpSession session, Model model) {
        model.addAttribute("book", bookService.get(id));
        addCustomerState(me, model);
        if (me != null && me.hasRole("CUSTOMER")) {
            rememberViewed(session, id);
        }
        return "catalog/book";
    }

    /** Keeps the last few books a customer opened (newest first), for "Recently viewed" on the dashboard. */
    static void rememberViewed(HttpSession session, Long bookId) {
        List<Long> ids = new ArrayList<>();
        if (session.getAttribute(RECENTLY_VIEWED) instanceof List<?> previous) {
            for (Object o : previous) {
                if (o instanceof Long l && !l.equals(bookId)) ids.add(l);
            }
        }
        ids.add(0, bookId);
        session.setAttribute(RECENTLY_VIEWED, new ArrayList<>(ids.subList(0, Math.min(ids.size(), RECENTLY_VIEWED_MAX))));
    }

    /** A price typed by the visitor, or null when empty or not a number (the filter is then ignored). */
    static BigDecimal parsePrice(String value) {
        if (value == null || value.isBlank()) return null;
        try {
            BigDecimal price = new BigDecimal(value.strip().replace("$", "").replace(",", ""));
            return price.signum() < 0 ? null : price;
        } catch (NumberFormatException e) {
            return null;
        }
    }

    private static String plain(BigDecimal price) {
        return price == null ? "" : price.stripTrailingZeros().toPlainString();
    }

    private static String catalogUrl(CatalogFilter filter, String sortKey) {
        UriComponentsBuilder url = UriComponentsBuilder.fromPath("/books");
        if (!filter.query().isEmpty()) url.queryParam("q", filter.query());
        url.queryParam("sort", sortKey);
        if (filter.inStockOnly()) url.queryParam("inStock", true);
        if (filter.minPrice() != null) url.queryParam("min", plain(filter.minPrice()));
        if (filter.maxPrice() != null) url.queryParam("max", plain(filter.maxPrice()));
        return url.encode().build().toUriString();
    }

    /** Public author page: bio, books, and the publishers they work with. */
    @GetMapping("/authors/{id}")
    public String author(@PathVariable Long id, @AuthenticationPrincipal AppUserDetails me, Model model) {
        AuthorProfile author = profileService.author(id);
        List<Book> books = bookService.byAuthor(id);
        model.addAttribute("author", author);
        model.addAttribute("books", books);
        model.addAttribute("partners", salesService.roster(Owner.AUTHOR, books));
        addCustomerState(me, model);
        return "catalog/author";
    }

    /** Public publisher page: their list of books and their authors. */
    @GetMapping("/publishers/{id}")
    public String publisher(@PathVariable Long id, @AuthenticationPrincipal AppUserDetails me, Model model) {
        PublisherProfile publisher = profileService.publisher(id);
        List<Book> books = bookService.byPublisher(id);
        model.addAttribute("publisher", publisher);
        model.addAttribute("books", books);
        model.addAttribute("partners", salesService.roster(Owner.PUBLISHER, books));
        addCustomerState(me, model);
        return "catalog/publisher";
    }

    private void addCustomerState(AppUserDetails me, Model model) {
        boolean customer = me != null && me.hasRole("CUSTOMER");
        model.addAttribute("isCustomer", customer);
        model.addAttribute("cartBookIds", customer ? cartService.bookIds(me.getId()) : Set.of());
        model.addAttribute("ownedBookIds", customer ? libraryService.ownedBookIds(me.getId()) : Set.of());
    }
}
