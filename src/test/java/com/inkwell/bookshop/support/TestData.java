package com.inkwell.bookshop.support;

import com.inkwell.bookshop.dto.BookForm;
import com.inkwell.bookshop.dto.RegistrationForm;
import com.inkwell.bookshop.model.Book;
import com.inkwell.bookshop.model.Role;
import com.inkwell.bookshop.model.User;
import com.inkwell.bookshop.repository.RoleRepository;
import com.inkwell.bookshop.service.AccountService;
import com.inkwell.bookshop.service.BookManagementService;
import com.inkwell.bookshop.service.BookManagementService.Owner;

import java.math.BigDecimal;
import java.util.UUID;

/**
 * Creates users and books through the real services, with unique names so tests don't clash.
 * Deliberately not component-scanned: tests bring it in with @Import(TestData.class).
 */
public class TestData {

    private final RoleRepository roleRepository;
    private final AccountService accountService;
    private final BookManagementService bookManagement;

    public TestData(RoleRepository roleRepository, AccountService accountService, BookManagementService bookManagement) {
        this.roleRepository = roleRepository;
        this.accountService = accountService;
        this.bookManagement = bookManagement;
    }

    public void ensureRoles() {
        for (String role : new String[]{"ROLE_ADMIN", "ROLE_AUTHOR", "ROLE_PUBLISHER", "ROLE_CUSTOMER"}) {
            if (!roleRepository.existsById(role)) {
                roleRepository.save(new Role(role));
            }
        }
    }

    public static RegistrationForm form(String role) {
        RegistrationForm form = new RegistrationForm();
        form.setUsername(role + "-" + UUID.randomUUID().toString().substring(0, 8));
        form.setName("Test " + role);
        form.setPassword("password123");
        form.setRoleType(role);
        form.setAddress("1 Test Street");
        form.setPhone("+60 123");
        if (role.equals("publisher")) {
            form.setCompanyName("Test Press " + form.getUsername());
        }
        return form;
    }

    public User user(String role) {
        ensureRoles();
        RegistrationForm form = form(role);
        return role.equals("admin") ? accountService.createByAdmin(form) : accountService.register(form);
    }

    public Book book(User author, User publisher, String price, int stock) {
        BookForm form = new BookForm();
        form.setTitle("Book " + UUID.randomUUID().toString().substring(0, 8));
        form.setDescription("A test book.");
        form.setPrice(new BigDecimal(price));
        form.setQuantity(stock);
        form.setOtherPartyId(publisher.getId());
        return bookManagement.create(Owner.AUTHOR, author.getId(), form);
    }
}
