package com.inkwell.bookshop.dto;

/** Someone a publisher or author works with: their name, public page and number of shared books. */
public record RosterEntry(Long id, String name, String url, long books) {
    public Long getId() { return id; }
    public String getName() { return name; }
    public String getUrl() { return url; }
    public long getBooks() { return books; }
}
