package com.inkwell.bookshop.config;

import com.inkwell.bookshop.service.BusinessException;
import com.inkwell.bookshop.service.NotFoundException;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.TypeMismatchException;
import org.springframework.http.HttpStatus;
import org.springframework.http.HttpStatusCode;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.security.core.AuthenticationException;
import org.springframework.web.ErrorResponse;
import org.springframework.web.bind.annotation.ControllerAdvice;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.servlet.ModelAndView;

/**
 * Renders the error page for anything a controller didn't handle, with the right HTTP
 * status and a message that never exposes exception details.
 */
@ControllerAdvice
public class GlobalExceptionHandler {
    private static final Logger logger = LoggerFactory.getLogger(GlobalExceptionHandler.class);

    @ExceptionHandler(Exception.class)
    public ModelAndView handleException(Exception ex) throws Exception {
        // Let Spring Security deal with these (login redirect / 403)
        if (ex instanceof AccessDeniedException || ex instanceof AuthenticationException) {
            throw ex;
        }

        HttpStatusCode status;
        String message;
        if (ex instanceof NotFoundException) {
            status = HttpStatus.NOT_FOUND;
            message = ex.getMessage();
        } else if (ex instanceof BusinessException) {
            status = HttpStatus.BAD_REQUEST;
            message = ex.getMessage();
        } else if (ex instanceof ErrorResponse errorResponse) {
            // e.g. NoResourceFoundException (404), MissingServletRequestParameterException (400)
            status = errorResponse.getStatusCode();
            message = status.value() == 404
                    ? "The page you are looking for does not exist."
                    : "The request could not be processed.";
        } else if (ex instanceof TypeMismatchException) {
            // e.g. /books/abc
            status = HttpStatus.BAD_REQUEST;
            message = "The request could not be processed.";
        } else {
            status = HttpStatus.INTERNAL_SERVER_ERROR;
            message = "An unexpected error occurred. Please try again later.";
        }

        if (status.is5xxServerError()) {
            logger.error("Unhandled exception", ex);
        } else {
            logger.debug("Request failed with {}: {}", status.value(), ex.toString());
        }

        ModelAndView mav = new ModelAndView("error");
        mav.setStatus(status);
        mav.addObject("error", message);
        mav.addObject("status", status.value());
        // Layout values normally added by GlobalModelAttributes, which doesn't run for exception views
        mav.addObject("currentPath", "");
        mav.addObject("currentUrl", "/");
        return mav;
    }
}
