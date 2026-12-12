package com.inkwell.bookshop.dto;

/** What was taken out of a cart, so the "Removed" message can offer Undo. */
public record RemovedCartItem(Long bookId, String title, int quantity) {
}
