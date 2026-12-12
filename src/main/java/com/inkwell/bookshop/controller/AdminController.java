package com.inkwell.bookshop.controller;

import com.inkwell.bookshop.dto.RegistrationForm;
import com.inkwell.bookshop.dto.UserEditForm;
import com.inkwell.bookshop.model.User;
import com.inkwell.bookshop.security.AppUserDetails;
import com.inkwell.bookshop.service.AccountService;
import com.inkwell.bookshop.service.BookService;
import com.inkwell.bookshop.service.UserService;
import com.inkwell.bookshop.service.OrderService;
import com.inkwell.bookshop.service.SalesService;
import com.inkwell.bookshop.service.PasswordResetService;
import jakarta.validation.Valid;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.validation.BindingResult;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.servlet.mvc.support.RedirectAttributes;

import java.util.HashMap;
import java.util.List;
import java.util.Map;

@Controller
@RequestMapping("/admin")
public class AdminController {

    private final UserService userService;
    private final BookService bookService;
    private final AccountService accountService;
    private final OrderService orderService;
    private final SalesService salesService;
    private final PasswordResetService passwordResetService;

    /** Books with this many copies or fewer show on the dashboard's restock list. */
    static final int LOW_STOCK = 3;

    public AdminController(UserService userService, BookService bookService, AccountService accountService,
                           OrderService orderService, SalesService salesService,
                           PasswordResetService passwordResetService) {
        this.passwordResetService = passwordResetService;
        this.orderService = orderService;
        this.salesService = salesService;
        this.userService = userService;
        this.bookService = bookService;
        this.accountService = accountService;
    }

    @GetMapping("/dashboard")
    public String dashboard(Model model) {
        model.addAttribute("userCount", userService.count());
        model.addAttribute("bookCount", bookService.count());
        model.addAttribute("roleCounts", userService.countByRole());
        model.addAttribute("orderCount", orderService.count());
        model.addAttribute("sales", salesService.storeSales());
        model.addAttribute("recentOrders", orderService.recent(5));
        model.addAttribute("lowStock", bookService.lowStock(LOW_STOCK));
        model.addAttribute("lowStockLimit", LOW_STOCK);
        model.addAttribute("resetRequests", passwordResetService.open());
        return "admin/dashboard";
    }

    /** Closes a forgotten-password request without changing the password. */
    @PostMapping("/password-requests/{userId}/dismiss")
    public String dismissResetRequest(@PathVariable Long userId, RedirectAttributes redirectAttributes) {
        passwordResetService.close(userId);
        redirectAttributes.addFlashAttribute("message", "Password request dismissed.");
        return "redirect:/admin/dashboard";
    }

    // ---- Orders ----

    @GetMapping("/orders")
    public String orders(Model model) {
        model.addAttribute("orders", orderService.all());
        model.addAttribute("revenue", orderService.revenue());
        return "admin/orders";
    }

    @GetMapping("/orders/{id}")
    public String order(@PathVariable Long id, Model model) {
        model.addAttribute("order", orderService.get(id));
        model.addAttribute("backUrl", "/admin/orders");
        model.addAttribute("backLabel", "All orders");
        return "orders/receipt";
    }

    @GetMapping("/users")
    public String users(@RequestParam(name = "q", required = false) String q,
                        @RequestParam(name = "role", required = false) String role,
                        @AuthenticationPrincipal AppUserDetails me, Model model) {
        List<User> users = userService.search(q, role);
        model.addAttribute("q", q == null ? "" : q.strip());
        model.addAttribute("role", role == null ? "" : role);
        model.addAttribute("isFiltered", (q != null && !q.isBlank()) || (role != null && !role.isBlank()));
        model.addAttribute("totalUsers", userService.count());
        Map<Long, String> roles = new HashMap<>();
        users.forEach(u -> roles.put(u.getId(), AccountService.currentRole(u)));
        model.addAttribute("users", users);
        model.addAttribute("roles", roles);
        model.addAttribute("myId", me.getId());
        return "admin/users";
    }

    @GetMapping("/users/new")
    public String newUserForm(Model model) {
        model.addAttribute("form", new RegistrationForm());
        return "admin/user-new";
    }

    @PostMapping("/users/new")
    public String createUser(@Valid @ModelAttribute("form") RegistrationForm form,
                             BindingResult result,
                             RedirectAttributes redirectAttributes) {
        if (result.hasErrors()) {
            return "admin/user-new";
        }
        try {
            accountService.createByAdmin(form);
        } catch (Exception e) {
            result.reject("create.failed", ErrorMessages.userMessage("Error adding user", e));
            return "admin/user-new";
        }
        redirectAttributes.addFlashAttribute("message", "User \"" + form.getUsername() + "\" added.");
        return "redirect:/admin/users";
    }

    @GetMapping("/users/{id}/edit")
    public String editUserForm(@PathVariable Long id, @AuthenticationPrincipal AppUserDetails me, Model model) {
        model.addAttribute("form", accountService.editFormFor(id));
        model.addAttribute("isSelf", id.equals(me.getId()));
        model.addAttribute("resetRequest", passwordResetService.openFor(id));
        return "admin/user-edit";
    }

    @PostMapping("/users/{id}/edit")
    public String updateUser(@PathVariable Long id,
                             @Valid @ModelAttribute("form") UserEditForm form,
                             BindingResult result,
                             @AuthenticationPrincipal AppUserDetails me,
                             Model model,
                             RedirectAttributes redirectAttributes) {
        form.setId(id); // the URL decides which user is edited
        model.addAttribute("isSelf", id.equals(me.getId()));
        model.addAttribute("resetRequest", passwordResetService.openFor(id));
        if (result.hasErrors()) {
            return "admin/user-edit";
        }
        try {
            boolean roleChanged = accountService.updateUser(form, me.getId());
            redirectAttributes.addFlashAttribute("message", roleChanged
                    ? "User updated. Role changed to " + AccountService.normalizeRole(form.getRole()) + "."
                    : "User updated.");
        } catch (Exception e) {
            result.reject("update.failed", ErrorMessages.userMessage("Error updating user", e));
            return "admin/user-edit";
        }
        return "redirect:/admin/users";
    }

    @PostMapping("/users/{id}/delete")
    public String deleteUser(@PathVariable Long id, @AuthenticationPrincipal AppUserDetails me,
                             RedirectAttributes redirectAttributes) {
        try {
            accountService.deleteUser(id, me.getId());
            redirectAttributes.addFlashAttribute("message", "User deleted.");
        } catch (Exception e) {
            redirectAttributes.addFlashAttribute("error", ErrorMessages.userMessage("Error deleting user", e));
        }
        return "redirect:/admin/users";
    }

    @GetMapping("/books")
    public String books(Model model) {
        model.addAttribute("books", bookService.findAll());
        model.addAttribute("lockedIds", bookService.lockedBookIds());
        return "admin/books";
    }

    @PostMapping("/books/{id}/delete")
    public String deleteBook(@PathVariable Long id, RedirectAttributes redirectAttributes) {
        try {
            bookService.delete(id);
            redirectAttributes.addFlashAttribute("message", "Book deleted.");
        } catch (Exception e) {
            redirectAttributes.addFlashAttribute("error", ErrorMessages.userMessage("Error deleting book", e));
        }
        return "redirect:/admin/books";
    }
}
