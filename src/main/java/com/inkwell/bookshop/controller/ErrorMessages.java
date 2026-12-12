package com.inkwell.bookshop.controller;

import com.inkwell.bookshop.service.BusinessException;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

/**
 * Turns an exception into a message that is safe to show to users.
 * Business rule messages are shown as-is. Anything else is logged and replaced by a
 * generic message, so SQL errors, table names and stack details never reach the page.
 */
final class ErrorMessages {
    private static final Logger logger = LoggerFactory.getLogger(ErrorMessages.class);

    private ErrorMessages() {
    }

    static String userMessage(String action, Exception e) {
        for (Throwable t = e; t != null; t = t.getCause()) {
            if (t instanceof BusinessException) {
                return t.getMessage();
            }
        }
        logger.error("{} failed", action, e);
        return action + ". Please try again.";
    }
}
