package com.inkwell.bookshop.controller;

import org.springframework.security.core.Authentication;
import org.springframework.security.core.GrantedAuthority;
import org.springframework.stereotype.Controller;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.servlet.mvc.support.RedirectAttributes;

import java.util.List;
import java.util.Set;
import java.util.stream.Collectors;

/** Sends each user to their role's dashboard after login. */
@Controller
public class DashboardController {

    // Checked in this order, in case a user ever has more than one role
    private static final List<String> ROLES_IN_ORDER = List.of("ADMIN", "AUTHOR", "PUBLISHER", "CUSTOMER");

    @GetMapping("/dashboard")
    public String redirectDashboard(Authentication auth, RedirectAttributes redirectAttributes) {
        Set<String> authorities = auth.getAuthorities().stream()
                .map(GrantedAuthority::getAuthority)
                .collect(Collectors.toSet());
        for (String role : ROLES_IN_ORDER) {
            if (authorities.contains("ROLE_" + role)) {
                return "redirect:/" + role.toLowerCase() + "/dashboard";
            }
        }
        redirectAttributes.addFlashAttribute("error", "Unauthorized role.");
        return "redirect:/login";
    }
}
