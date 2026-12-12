package com.inkwell.bookshop.controller;

import com.inkwell.bookshop.dto.BookForm;
import com.inkwell.bookshop.dto.PartyOption;
import com.inkwell.bookshop.dto.ProfileForm;
import com.inkwell.bookshop.security.AppUserDetails;
import com.inkwell.bookshop.service.AccountService;
import com.inkwell.bookshop.service.BookManagementService;
import com.inkwell.bookshop.service.SalesService;
import com.inkwell.bookshop.model.Book;
import com.inkwell.bookshop.service.BookManagementService.Owner;
import jakarta.validation.Valid;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.ui.Model;
import org.springframework.validation.BindingResult;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.servlet.mvc.support.RedirectAttributes;

import java.util.List;

/**
 * Pages shared by authors and publishers: dashboard, profile, and adding, editing and
 * deleting their books. Subclasses only set the URL prefix (via @RequestMapping), the
 * wording, and the "other party" dropdown. Views live in templates/owner/ and
 * templates/account/ and are shared too.
 */
public abstract class BookOwnerController {

    private final Owner owner;
    private final String area;        // "author" -> URLs /author/...
    private final String bookWord;    // "book" or "publication"
    private final String otherLabel;  // "Publisher" or "Author"
    private final BookManagementService bookManagement;
    private final AccountService accountService;
    private final SalesService salesService;

    protected BookOwnerController(Owner owner, String area, String bookWord, String otherLabel,
                                  BookManagementService bookManagement, AccountService accountService,
                                  SalesService salesService) {
        this.salesService = salesService;
        this.owner = owner;
        this.area = area;
        this.bookWord = bookWord;
        this.otherLabel = otherLabel;
        this.bookManagement = bookManagement;
        this.accountService = accountService;
    }

    /** Choices for the other side of a book: publishers for authors, authors for publishers. */
    protected abstract List<PartyOption> otherParties();

    /** Available to every view of this controller. */
    @ModelAttribute
    public void commonAttributes(Model model) {
        model.addAttribute("area", area);
        model.addAttribute("bookWord", bookWord);
        model.addAttribute("otherLabel", otherLabel);
    }

    @GetMapping("/dashboard")
    public String dashboard(@AuthenticationPrincipal AppUserDetails me, Model model) {
        List<Book> books = bookManagement.booksOf(owner, me.getId());
        model.addAttribute("bookCount", books.size());
        model.addAttribute("recentBooks", books.stream().limit(5).toList());
        model.addAttribute("sales", salesService.salesOf(owner, me.getId()));
        // A publisher's authors, or an author's publishers
        model.addAttribute("roster", salesService.roster(owner, books));
        return "owner/dashboard";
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
        return "redirect:/" + area + "/profile";
    }

    private String profileView(AppUserDetails me, Model model) {
        model.addAttribute("username", me.getUsername());
        model.addAttribute("profileAction", "/" + area + "/profile");
        model.addAttribute("showCompany", owner == Owner.PUBLISHER);
        model.addAttribute("showBio", owner == Owner.AUTHOR);
        model.addAttribute("publicUrl", (owner == Owner.AUTHOR ? "/authors/" : "/publishers/") + me.getId());
        return "account/profile";
    }

    // ---- Books ----

    @GetMapping("/books")
    public String books(@AuthenticationPrincipal AppUserDetails me, Model model) {
        model.addAttribute("books", bookManagement.booksOf(owner, me.getId()));
        model.addAttribute("sales", salesService.salesOf(owner, me.getId()));
        model.addAttribute("lockedIds", bookManagement.lockedBookIds());
        return "owner/books";
    }

    @GetMapping("/books/new")
    public String newBookForm(Model model) {
        model.addAttribute("form", new BookForm());
        return bookFormView(model, null);
    }

    @PostMapping("/books/new")
    public String createBook(@Valid @ModelAttribute("form") BookForm form,
                             BindingResult result,
                             @AuthenticationPrincipal AppUserDetails me,
                             Model model,
                             RedirectAttributes redirectAttributes) {
        if (result.hasErrors()) {
            return bookFormView(model, null);
        }
        try {
            bookManagement.create(owner, me.getId(), form);
        } catch (Exception e) {
            result.reject("book.failed", ErrorMessages.userMessage("Error adding " + bookWord, e));
            return bookFormView(model, null);
        }
        redirectAttributes.addFlashAttribute("message", "\"" + form.getTitle() + "\" added.");
        return "redirect:/" + area + "/books";
    }

    @GetMapping("/books/{id}/edit")
    public String editBookForm(@PathVariable Long id, @AuthenticationPrincipal AppUserDetails me, Model model) {
        model.addAttribute("form", bookManagement.formFor(owner, me.getId(), id));
        return bookFormView(model, id);
    }

    @PostMapping("/books/{id}/edit")
    public String updateBook(@PathVariable Long id,
                             @Valid @ModelAttribute("form") BookForm form,
                             BindingResult result,
                             @AuthenticationPrincipal AppUserDetails me,
                             Model model,
                             RedirectAttributes redirectAttributes) {
        if (result.hasErrors()) {
            return bookFormView(model, id);
        }
        try {
            bookManagement.update(owner, me.getId(), id, form);
        } catch (Exception e) {
            result.reject("book.failed", ErrorMessages.userMessage("Error updating " + bookWord, e));
            return bookFormView(model, id);
        }
        redirectAttributes.addFlashAttribute("message", "\"" + form.getTitle() + "\" updated.");
        return "redirect:/" + area + "/books";
    }

    @PostMapping("/books/{id}/delete")
    public String deleteBook(@PathVariable Long id, @AuthenticationPrincipal AppUserDetails me,
                             RedirectAttributes redirectAttributes) {
        try {
            bookManagement.delete(owner, me.getId(), id);
            redirectAttributes.addFlashAttribute("message", "Book deleted.");
        } catch (Exception e) {
            redirectAttributes.addFlashAttribute("error", ErrorMessages.userMessage("Error deleting " + bookWord, e));
        }
        return "redirect:/" + area + "/books";
    }

    /** @param bookId null when adding a new book */
    private String bookFormView(Model model, Long bookId) {
        model.addAttribute("bookId", bookId);
        model.addAttribute("otherParties", otherParties());
        return "owner/book-form";
    }
}
