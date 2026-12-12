package com.inkwell.bookshop.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;

/** Sign-up form, also used by admins to add users. */
public class RegistrationForm {

    @NotBlank(message = "Choose a username.")
    @Size(min = 3, max = 50, message = "Username must be 3 to 50 characters.")
    @Pattern(regexp = "^[A-Za-z0-9._-]*$", message = "Use only letters, numbers, dots, dashes and underscores.")
    private String username;

    @NotBlank(message = "Enter your full name.")
    @Size(max = 100, message = "Name can be at most 100 characters.")
    private String name;

    @NotBlank(message = "Choose a password.")
    @Size(min = 8, max = 72, message = "Password must be 8 to 72 characters.")
    private String password;

    @NotBlank(message = "Choose a role.")
    private String roleType;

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

    public String getUsername() { return username; }
    public void setUsername(String username) { this.username = username == null ? null : username.trim(); }

    public String getName() { return name; }
    public void setName(String name) { this.name = name == null ? null : name.trim(); }

    public String getPassword() { return password; }
    public void setPassword(String password) { this.password = password; }

    public String getRoleType() { return roleType; }
    public void setRoleType(String roleType) { this.roleType = roleType; }

    public String getAddress() { return address; }
    public void setAddress(String address) { this.address = address; }

    public String getPhone() { return phone; }
    public void setPhone(String phone) { this.phone = phone; }

    public String getCompanyName() { return companyName; }
    public void setCompanyName(String companyName) { this.companyName = companyName; }
}
