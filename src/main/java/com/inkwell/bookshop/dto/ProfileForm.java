package com.inkwell.bookshop.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;

/** A logged-in user editing their own profile. The username can't be changed here. */
public class ProfileForm {

    @NotBlank(message = "Enter your full name.")
    @Size(max = 100, message = "Name can be at most 100 characters.")
    private String name;

    // Optional: empty keeps the current password
    @Pattern(regexp = "^$|^.{8,72}$", message = "New password must be 8 to 72 characters.")
    private String newPassword;

    @Size(max = 500, message = "Address can be at most 500 characters.")
    private String address;

    @Size(max = 20, message = "Phone can be at most 20 characters.")
    @Pattern(regexp = "^[0-9+()\\-\\s]*$", message = "Use only digits, spaces and + ( ) -.")
    private String phone;

    @Size(max = 150, message = "Company name can be at most 150 characters.")
    private String companyName;

    // Authors only: a short public biography
    @Size(max = 2000, message = "Bio can be at most 2000 characters.")
    private String bio;

    public String getBio() { return bio; }
    public void setBio(String bio) { this.bio = bio; }

    public ProfileDetails profileDetails() {
        return new ProfileDetails(address, phone, companyName);
    }

    public String getName() { return name; }
    public void setName(String name) { this.name = name == null ? null : name.trim(); }

    public String getNewPassword() { return newPassword; }
    public void setNewPassword(String newPassword) { this.newPassword = newPassword; }

    public String getAddress() { return address; }
    public void setAddress(String address) { this.address = address; }

    public String getPhone() { return phone; }
    public void setPhone(String phone) { this.phone = phone; }

    public String getCompanyName() { return companyName; }
    public void setCompanyName(String companyName) { this.companyName = companyName; }
}
