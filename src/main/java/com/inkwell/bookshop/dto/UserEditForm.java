package com.inkwell.bookshop.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;

/** Admin form for changing an existing user. */
public class UserEditForm {

    private Long id;

    @NotBlank(message = "Enter a username.")
    @Size(min = 3, max = 50, message = "Username must be 3 to 50 characters.")
    @Pattern(regexp = "^[A-Za-z0-9._-]*$", message = "Use only letters, numbers, dots, dashes and underscores.")
    private String username;

    @NotBlank(message = "Enter a name.")
    @Size(max = 100, message = "Name can be at most 100 characters.")
    private String name;

    // Optional: empty keeps the current password
    @Pattern(regexp = "^$|^.{8,72}$", message = "New password must be 8 to 72 characters.")
    private String newPassword;

    @NotBlank(message = "Choose a role.")
    private String role;

    @Size(max = 500, message = "Address can be at most 500 characters.")
    private String address;

    @Size(max = 20, message = "Phone can be at most 20 characters.")
    @Pattern(regexp = "^[0-9+()\\-\\s]*$", message = "Use only digits, spaces and + ( ) -.")
    private String phone;

    @Size(max = 150, message = "Company name can be at most 150 characters.")
    private String companyName;

    public ProfileDetails profileDetails() {
        return new ProfileDetails(address, phone, companyName);
    }

    public Long getId() { return id; }
    public void setId(Long id) { this.id = id; }

    public String getUsername() { return username; }
    public void setUsername(String username) { this.username = username == null ? null : username.trim(); }

    public String getName() { return name; }
    public void setName(String name) { this.name = name == null ? null : name.trim(); }

    public String getNewPassword() { return newPassword; }
    public void setNewPassword(String newPassword) { this.newPassword = newPassword; }

    public String getRole() { return role; }
    public void setRole(String role) { this.role = role; }

    public String getAddress() { return address; }
    public void setAddress(String address) { this.address = address; }

    public String getPhone() { return phone; }
    public void setPhone(String phone) { this.phone = phone; }

    public String getCompanyName() { return companyName; }
    public void setCompanyName(String companyName) { this.companyName = companyName; }
}
