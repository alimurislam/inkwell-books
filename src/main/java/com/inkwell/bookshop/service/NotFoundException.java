package com.inkwell.bookshop.service;

/** A requested book, user or item doesn't exist (or isn't visible to this user). Shown as a 404. */
public class NotFoundException extends BusinessException {
    public NotFoundException(String message) {
        super(message);
    }
}
