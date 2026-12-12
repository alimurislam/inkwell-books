package com.inkwell.bookshop.controller;

import com.inkwell.bookshop.dto.ProfileForm;
import com.inkwell.bookshop.dto.RemovedCartItem;
import com.inkwell.bookshop.model.CartItem;
import com.inkwell.bookshop.security.AppUserDetails;
import com.inkwell.bookshop.service.AccountService;
import com.inkwell.bookshop.service.BookService;
import com.inkwell.bookshop.service.CartService;
import com.inkwell.bookshop.service.CheckoutService;
import com.inkwell.bookshop.service.LibraryService;
import com.inkwell.bookshop.service.OrderService;
import com.inkwell.bookshop.service.ReadingService;
import com.inkwell.bookshop.service.RecommendationService;
import com.inkwell.bookshop.model.ReadingProgress;
import com.inkwell.bookshop.model.ReadingProgress.Status;
import com.inkwell.bookshop.model.BookOrder;
import jakarta.servlet.http.HttpSession;
import jakarta.validation.Valid;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.validation.BindingResult;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.servlet.mvc.support.RedirectAttributes;

import java.util.List;

/** Customer pages: dashboard, cart, checkout, library and profile. Browsing is in {@link CatalogController}. */
@Controller
@RequestMapping("/customer")
public class CustomerController {

    private final BookService bookService;
    private final CartService cartService;
    private final CheckoutService checkoutService;
    private final LibraryService libraryService;
    private final AccountService accountService;
    private final OrderService orderService;
    private final ReadingService readingService;
    private final RecommendationService recommendationService;

    public CustomerController(BookService bookService,
                              CartService cartService,
                              CheckoutService checkoutService,
                              LibraryService libraryService,
                              AccountService accountService,
                              OrderService orderService,
                              ReadingService readingService,
                              RecommendationService recommendationService) {
        this.readingService = readingService;
        this.recommendationService = recommendationService;
        this.bookService = bookService;
        this.cartService = cartService;
        this.checkoutService = checkoutService;
        this.libraryService = libraryService;
        this.accountService = accountService;
        this.orderService = orderService;
    }

    @GetMapping("/dashboard")
    public String dashboard(@AuthenticationPrincipal AppUserDetails me, HttpSession session, Model model) {
        model.addAttribute("libraryCount", libraryService.count(me.getId()));
        model.addAttribute("newBooks", bookService.newest(4));
        // Lets the book cards show "Add to cart" / "In your library", as on the browse page
        model.addAttribute("isCustomer", true);
        model.addAttribute("cartBookIds", cartService.bookIds(me.getId()));
        model.addAttribute("ownedBookIds", libraryService.ownedBookIds(me.getId()));
        model.addAttribute("recentBooks", bookService.findInOrder(recentlyViewedIds(session)));
        model.addAttribute("reading", readingService.currentlyReading(me.getId(), 3));
        model.addAttribute("recommended", recommendationService.forCustomer(me.getId(), 4));
        model.addAttribute("orderCount", orderService.countOf(me.getId()));
        return "customer/dashboard";
    }

    /** Book ids saved by {@link CatalogController} as the customer opens book pages (newest first). */
    private static List<Long> recentlyViewedIds(HttpSession session) {
        if (!(session.getAttribute(CatalogController.RECENTLY_VIEWED) instanceof List<?> ids)) return List.of();
        return ids.stream().filter(Long.class::isInstance).map(Long.class::cast).toList();
    }

    // ---- Cart ----

    @GetMapping("/cart")
    public String cart(@AuthenticationPrincipal AppUserDetails me, Model model) {
        List<CartItem> items = cartService.items(me.getId());
        model.addAttribute("items", items);
        model.addAttribute("total", CartService.total(items));
        return "customer/cart";
    }

    @PostMapping("/cart/add/{bookId}")
    public String addToCart(@PathVariable Long bookId,
                            @RequestParam(required = false) String returnTo,
                            @AuthenticationPrincipal AppUserDetails me,
                            RedirectAttributes redirectAttributes) {
        try {
            cartService.add(me.getId(), bookId);
            redirectAttributes.addFlashAttribute("message", "Added to your cart.");
            redirectAttributes.addFlashAttribute("messageLink", "/customer/cart");
            redirectAttributes.addFlashAttribute("messageLinkLabel", "View cart");
        } catch (Exception e) {
            redirectAttributes.addFlashAttribute("error", ErrorMessages.userMessage("Error adding book to cart", e));
        }
        return "redirect:" + safeReturnPath(returnTo, "/books/" + bookId);
    }

    @PostMapping("/cart/items/{itemId}/quantity")
    public String updateQuantity(@PathVariable Long itemId, @RequestParam int quantity,
                                 @AuthenticationPrincipal AppUserDetails me,
                                 RedirectAttributes redirectAttributes) {
        try {
            cartService.updateQuantity(me.getId(), itemId, quantity);
            redirectAttributes.addFlashAttribute("message", "Quantity updated.");
        } catch (Exception e) {
            redirectAttributes.addFlashAttribute("error", ErrorMessages.userMessage("Error updating cart", e));
        }
        return "redirect:/customer/cart";
    }

    @PostMapping("/cart/items/{itemId}/remove")
    public String removeFromCart(@PathVariable Long itemId, @AuthenticationPrincipal AppUserDetails me,
                                 RedirectAttributes redirectAttributes) {
        try {
            RemovedCartItem removed = cartService.remove(me.getId(), itemId);
            redirectAttributes.addFlashAttribute("message", "“" + removed.title() + "” was removed from your cart.");
            // The toast offers Undo: a small POST form that puts the same copies back
            redirectAttributes.addFlashAttribute("undoUrl", "/customer/cart/restore/" + removed.bookId());
            redirectAttributes.addFlashAttribute("undoQuantity", removed.quantity());
        } catch (Exception e) {
            redirectAttributes.addFlashAttribute("error", ErrorMessages.userMessage("Error removing item", e));
        }
        return "redirect:/customer/cart";
    }

    /** Undo for "Removed from your cart": adds the same number of copies back. */
    @PostMapping("/cart/restore/{bookId}")
    public String restoreToCart(@PathVariable Long bookId, @RequestParam(defaultValue = "1") int quantity,
                                @AuthenticationPrincipal AppUserDetails me,
                                RedirectAttributes redirectAttributes) {
        try {
            cartService.add(me.getId(), bookId, quantity);
            redirectAttributes.addFlashAttribute("message", "Put back in your cart.");
        } catch (Exception e) {
            redirectAttributes.addFlashAttribute("error", ErrorMessages.userMessage("Could not put the book back", e));
        }
        return "redirect:/customer/cart";
    }

    @PostMapping("/checkout")
    public String checkout(@AuthenticationPrincipal AppUserDetails me, RedirectAttributes redirectAttributes) {
        try {
            BookOrder order = checkoutService.checkout(me.getId());
            redirectAttributes.addFlashAttribute("message", thanks(order));
            return "redirect:/customer/orders/" + order.getId();
        } catch (Exception e) {
            // Nothing was bought: the checkout transaction was rolled back
            redirectAttributes.addFlashAttribute("error", ErrorMessages.userMessage("Checkout failed", e));
            return "redirect:/customer/cart";
        }
    }

    /** "Buy now" on a book page: one copy, straight to an order, without the cart. */
    @PostMapping("/buy/{bookId}")
    public String buyNow(@PathVariable Long bookId, @AuthenticationPrincipal AppUserDetails me,
                         RedirectAttributes redirectAttributes) {
        try {
            BookOrder order = checkoutService.buyNow(me.getId(), bookId);
            redirectAttributes.addFlashAttribute("message", thanks(order));
            return "redirect:/customer/orders/" + order.getId();
        } catch (Exception e) {
            redirectAttributes.addFlashAttribute("error", ErrorMessages.userMessage("Purchase failed", e));
            return "redirect:/books/" + bookId;
        }
    }

    private static String thanks(BookOrder order) {
        int copies = order.getCopies();
        return "Thank you! Order " + order.getNumber() + " is complete: " + copies
                + (copies == 1 ? " book was" : " books were") + " added to your library.";
    }

    // ---- Orders ----

    @GetMapping("/orders")
    public String orders(@AuthenticationPrincipal AppUserDetails me, Model model) {
        model.addAttribute("orders", orderService.ordersOf(me.getId()));
        return "customer/orders";
    }

    @GetMapping("/orders/{id}")
    public String order(@PathVariable Long id, @AuthenticationPrincipal AppUserDetails me, Model model) {
        model.addAttribute("order", orderService.orderOf(me.getId(), id));
        model.addAttribute("backUrl", "/customer/orders");
        model.addAttribute("backLabel", "Your orders");
        return "orders/receipt";
    }

    // ---- Library ----

    @GetMapping("/library")
    public String library(@AuthenticationPrincipal AppUserDetails me, Model model) {
        model.addAttribute("entries", libraryService.entries(me.getId()));
        model.addAttribute("progress", readingService.progressOf(me.getId()));
        model.addAttribute("statuses", Status.values());
        return "customer/library";
    }

    /** Saves the reading status and bookmark (page) of a book in the library. */
    @PostMapping("/library/{bookId}/progress")
    public String saveProgress(@PathVariable Long bookId,
                               @RequestParam(name = "status", required = false) Status status,
                               @RequestParam(name = "page", required = false) Integer page,
                               @AuthenticationPrincipal AppUserDetails me,
                               RedirectAttributes redirectAttributes) {
        try {
            ReadingProgress saved = readingService.update(me.getId(), bookId, status, page);
            String where = saved.getStatus() == Status.FINISHED ? "marked as finished"
                    : saved.getCurrentPage() > 0 ? "bookmarked at page " + saved.getCurrentPage()
                    : "marked as " + saved.getStatus().getLabel().toLowerCase(java.util.Locale.ROOT);
            redirectAttributes.addFlashAttribute("message", "“" + saved.getBook().getTitle() + "” " + where + ".");
        } catch (Exception e) {
            redirectAttributes.addFlashAttribute("error", ErrorMessages.userMessage("Could not save your progress", e));
        }
        return "redirect:/customer/library#book-" + bookId;
    }

    @PostMapping("/library/{id}/remove")
    public String removeFromLibrary(@PathVariable Long id, @AuthenticationPrincipal AppUserDetails me,
                                    RedirectAttributes redirectAttributes) {
        try {
            String title = libraryService.remove(me.getId(), id);
            redirectAttributes.addFlashAttribute("message", "“" + title + "” was removed from your library.");
        } catch (Exception e) {
            redirectAttributes.addFlashAttribute("error", ErrorMessages.userMessage("Error removing book", e));
        }
        return "redirect:/customer/library";
    }

    // ---- Profile ----

    @GetMapping("/profile")
    public String profile(@AuthenticationPrincipal AppUserDetails me, Model model) {
        model.addAttribute("form", accountService.profileFormFor(me.getId()));
        return profileView(me, model);
    }

    @PostMapping("/profile")
    public String updateProfile(@Valid @ModelAttribute("form") ProfileForm form,
                                BindingResult result,
                                @AuthenticationPrincipal AppUserDetails me,
                                Model model,
                                RedirectAttributes redirectAttributes) {
        if (result.hasErrors()) {
            return profileView(me, model);
        }
        try {
            accountService.updateOwnProfile(me.getId(), form);
        } catch (Exception e) {
            result.reject("profile.failed", ErrorMessages.userMessage("Error updating profile", e));
            return profileView(me, model);
        }
        redirectAttributes.addFlashAttribute("message", "Profile updated.");
        return "redirect:/customer/profile";
    }

    private String profileView(AppUserDetails me, Model model) {
        model.addAttribute("username", me.getUsername());
        model.addAttribute("profileAction", "/customer/profile");
        model.addAttribute("showCompany", false);
        return "account/profile";
    }

    /** Only same-site paths, so the parameter can't be used to redirect to another website. */
    static String safeReturnPath(String returnTo, String fallback) {
        if (returnTo == null || !returnTo.startsWith("/") || returnTo.startsWith("//") || returnTo.contains("\\")) {
            return fallback;
        }
        return returnTo;
    }
}
