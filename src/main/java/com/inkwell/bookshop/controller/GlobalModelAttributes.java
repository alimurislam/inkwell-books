package com.inkwell.bookshop.controller;

import com.inkwell.bookshop.security.AppUserDetails;
import com.inkwell.bookshop.service.CartService;
import jakarta.servlet.http.HttpServletRequest;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.ControllerAdvice;
import org.springframework.web.bind.annotation.ModelAttribute;

/** Values every page's layout needs: the current path (for the active nav link) and the cart badge. */
@ControllerAdvice
public class GlobalModelAttributes {

    private final CartService cartService;

    public GlobalModelAttributes(CartService cartService) {
        this.cartService = cartService;
    }

    @ModelAttribute("currentPath")
    public String currentPath(HttpServletRequest request) {
        return request.getRequestURI().substring(request.getContextPath().length());
    }

    /** Path plus query string, used as the "come back here" target of add-to-cart forms. */
    @ModelAttribute("currentUrl")
    public String currentUrl(HttpServletRequest request) {
        String query = request.getQueryString();
        return currentPath(request) + (query == null ? "" : "?" + query);
    }

    @ModelAttribute("cartCount")
    public Long cartCount(@AuthenticationPrincipal AppUserDetails me) {
        return me != null && me.hasRole("CUSTOMER") ? cartService.count(me.getId()) : null;
    }
}
