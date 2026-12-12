package com.inkwell.bookshop.controller;

import com.inkwell.bookshop.dto.RegistrationForm;
import com.inkwell.bookshop.service.AccountService;
import com.inkwell.bookshop.service.PasswordResetService;
import jakarta.validation.Valid;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.security.core.userdetails.UserDetails;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.validation.BindingResult;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.ModelAttribute;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.servlet.mvc.support.RedirectAttributes;

@Controller
public class AuthController {

    private final AccountService accountService;
    private final PasswordResetService passwordResetService;

    public AuthController(AccountService accountService, PasswordResetService passwordResetService) {
        this.accountService = accountService;
        this.passwordResetService = passwordResetService;
    }

    @GetMapping("/login")
    public String loginPage(@AuthenticationPrincipal UserDetails me) {
        // Already signed in: go straight to the dashboard
        return me != null ? "redirect:/dashboard" : "auth/login";
    }

    /** Forgotten password: files a request for an admin. Same answer whether or not the username exists. */
    @GetMapping("/forgot-password")
    public String forgotPasswordPage(@AuthenticationPrincipal UserDetails me) {
        return me != null ? "redirect:/dashboard" : "auth/forgot-password";
    }

    @PostMapping("/forgot-password")
    public String forgotPassword(@RequestParam(name = "username", defaultValue = "") String username,
                                 @RequestParam(name = "note", required = false) String note,
                                 RedirectAttributes redirectAttributes) {
        if (username.isBlank()) {
            redirectAttributes.addFlashAttribute("error", "Enter your username.");
            return "redirect:/forgot-password";
        }
        passwordResetService.request(username, note);
        redirectAttributes.addFlashAttribute("message",
                "Request sent. If that account exists, an administrator will set a new password and let you know.");
        return "redirect:/login";
    }

    @GetMapping("/register")
    public String registerPage(@AuthenticationPrincipal UserDetails me, Model model) {
        if (me != null) {
            return "redirect:/dashboard";
        }
        model.addAttribute("form", new RegistrationForm());
        return "auth/register";
    }

    @PostMapping("/register")
    public String register(@Valid @ModelAttribute("form") RegistrationForm form,
                           BindingResult result,
                           RedirectAttributes redirectAttributes) {
        if (!AccountService.SELF_REGISTER_ROLES.contains(AccountService.normalizeRole(form.getRoleType()))) {
            result.rejectValue("roleType", "role.invalid", "Choose customer, author or publisher.");
        }
        if (result.hasErrors()) {
            return "auth/register";
        }
        try {
            accountService.register(form);
        } catch (Exception e) {
            result.reject("register.failed", ErrorMessages.userMessage("Registration failed", e));
            return "auth/register";
        }
        redirectAttributes.addFlashAttribute("message", "Account created. You can sign in now.");
        return "redirect:/login";
    }
}
