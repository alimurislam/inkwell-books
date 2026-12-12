package com.inkwell.bookshop.dto;

/** Contact details stored on a role profile. companyName is only used for publishers. */
public record ProfileDetails(String address, String phone, String companyName) {
}
