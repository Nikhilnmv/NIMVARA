package com.nimvara.common.exception;

import lombok.extern.slf4j.Slf4j;
import org.springframework.http.HttpStatus;
import org.springframework.ui.Model;
import org.springframework.web.bind.annotation.ControllerAdvice;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.multipart.MaxUploadSizeExceededException;
import org.springframework.web.servlet.mvc.support.RedirectAttributes;

import jakarta.servlet.http.HttpServletRequest;

/**
 * Global exception handler for Thymeleaf MVC controllers.
 * Renders user-friendly error pages instead of raw Whitelabel Error pages.
 */
@ControllerAdvice
@Slf4j
public class GlobalExceptionHandler {

    @ResponseStatus(HttpStatus.NOT_FOUND)
    @ExceptionHandler(ResourceNotFoundException.class)
    public String handleNotFound(ResourceNotFoundException ex, Model model, HttpServletRequest request) {
        log.warn("Resource not found: {} [URI: {}]", ex.getMessage(), request.getRequestURI());
        model.addAttribute("error", ex.getMessage());
        model.addAttribute("path", request.getRequestURI());
        model.addAttribute("pageTitle", "Page Not Found");
        return "error/404";
    }

    @ResponseStatus(HttpStatus.BAD_REQUEST)
    @ExceptionHandler(IllegalArgumentException.class)
    public String handleBadRequest(IllegalArgumentException ex, Model model, HttpServletRequest request) {
        log.warn("Bad request: {} [URI: {}]", ex.getMessage(), request.getRequestURI());
        model.addAttribute("error", ex.getMessage());
        model.addAttribute("path", request.getRequestURI());
        model.addAttribute("pageTitle", "Bad Request");
        return "error/400";
    }

    @ExceptionHandler(MaxUploadSizeExceededException.class)
    public String handleMaxUploadSize(MaxUploadSizeExceededException ex, RedirectAttributes redirectAttributes) {
        log.warn("File upload too large: {}", ex.getMessage());
        redirectAttributes.addFlashAttribute("errorMessage", "File is too large. Maximum upload size is 50MB.");
        return "redirect:/dashboard";
    }

    @ResponseStatus(HttpStatus.FORBIDDEN)
    @ExceptionHandler(SecurityException.class)
    public String handleSecurityException(SecurityException ex, Model model, HttpServletRequest request) {
        log.error("Security violation: {} [URI: {}]", ex.getMessage(), request.getRequestURI());
        model.addAttribute("error", "Access denied.");
        model.addAttribute("path", request.getRequestURI());
        model.addAttribute("pageTitle", "Access Denied");
        return "error/403";
    }

    @ResponseStatus(HttpStatus.INTERNAL_SERVER_ERROR)
    @ExceptionHandler(Exception.class)
    public String handleGenericException(Exception ex, Model model, HttpServletRequest request) {
        log.error("Unexpected error at {}: {}", request.getRequestURI(), ex.getMessage(), ex);
        model.addAttribute("error", "Exception: " + ex.getMessage() + " | Type: " + ex.getClass().getName());
        model.addAttribute("path", request.getRequestURI());
        model.addAttribute("pageTitle", "Something Went Wrong");
        return "error/500";
    }
}
