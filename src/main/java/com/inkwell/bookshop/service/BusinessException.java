package com.inkwell.bookshop.service;

/**
 * A rule violation whose message is safe to show to the user as-is
 * (for example "Only 2 copies left"). Being a RuntimeException, it also rolls back
 * any surrounding @Transactional method.
 */
public class BusinessException extends RuntimeException {
    public BusinessException(String message) {
        super(message);
    }
}
