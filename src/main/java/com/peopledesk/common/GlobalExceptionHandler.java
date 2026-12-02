package com.peopledesk.common;

import jakarta.servlet.http.HttpServletRequest;
import lombok.extern.slf4j.Slf4j;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.http.HttpStatus;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.web.ErrorResponse;
import org.springframework.web.bind.annotation.ControllerAdvice;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.multipart.MaxUploadSizeExceededException;
import org.springframework.web.servlet.mvc.support.RedirectAttributes;

import java.net.URI;

/** Friendly error handling. Internal details are logged, never shown to the user. */
@Slf4j
@ControllerAdvice
public class GlobalExceptionHandler {

    @ExceptionHandler(BusinessException.class)
    public String business(BusinessException ex, HttpServletRequest req, RedirectAttributes ra) {
        ra.addFlashAttribute("error", ex.getMessage());
        return "redirect:" + backPath(req);
    }

    @ExceptionHandler(DataIntegrityViolationException.class)
    public String integrity(DataIntegrityViolationException ex, HttpServletRequest req, RedirectAttributes ra) {
        log.warn("Data integrity violation: {}", ex.getMostSpecificCause().getMessage());
        ra.addFlashAttribute("error", "That record already exists or conflicts with existing data. Please refresh and try again.");
        return "redirect:" + backPath(req);
    }

    @ExceptionHandler(MaxUploadSizeExceededException.class)
    public String tooLarge(HttpServletRequest req, RedirectAttributes ra) {
        ra.addFlashAttribute("error", "The file is too large. The maximum size is 2 MB.");
        return "redirect:" + backPath(req);
    }

    @ExceptionHandler(AccessDeniedException.class)
    @ResponseStatus(HttpStatus.FORBIDDEN)
    public String denied() {
        return "error/403";
    }

    @ExceptionHandler(Exception.class)
    public String unexpected(Exception ex, HttpServletRequest req) throws Exception {
        // Spring's own web exceptions (404, 405, 400...) keep their normal status handling.
        if (ex instanceof ErrorResponse) throw ex;
        log.error("Unexpected error on {} {}", req.getMethod(), req.getRequestURI(), ex);
        req.setAttribute("jakarta.servlet.error.status_code", 500);
        return "error/500";
    }

    /** Same-site path of the page the user came from (never an external address). */
    private String backPath(HttpServletRequest req) {
        String referer = req.getHeader("Referer");
        if (referer != null) {
            try {
                URI uri = URI.create(referer);
                String path = uri.getRawPath();
                if (req.getServerName().equalsIgnoreCase(uri.getHost()) && path != null
                        && path.startsWith("/") && !path.startsWith("//")) {
                    String ctx = req.getContextPath();
                    if (!ctx.isEmpty() && path.startsWith(ctx)) path = path.substring(ctx.length());
                    return path + (uri.getRawQuery() != null ? "?" + uri.getRawQuery() : "");
                }
            } catch (IllegalArgumentException ignored) {
                // fall through
            }
        }
        return "/dashboard";
    }
}
