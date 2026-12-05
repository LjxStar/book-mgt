package com.bookmgt.handler;

import com.bookmgt.common.BizException;
import jakarta.servlet.http.HttpServletRequest;
import org.springframework.validation.BindException;
import org.springframework.validation.FieldError;
import org.springframework.web.bind.ServletRequestBindingException;
import org.springframework.web.bind.annotation.ControllerAdvice;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.method.annotation.MethodArgumentTypeMismatchException;
import org.springframework.web.multipart.MaxUploadSizeExceededException;
import org.springframework.web.servlet.support.RequestContextUtils;

import java.net.URI;

@ControllerAdvice
public class GlobalExceptionHandler {
    @ExceptionHandler(BizException.class)
    String business(BizException exception, HttpServletRequest request) {
        return redirectWithError(request, exception.getMessage());
    }

    @ExceptionHandler(MaxUploadSizeExceededException.class)
    String tooLarge(HttpServletRequest request) {
        return redirectWithError(request, "图片不能超过 2MB");
    }

    @ExceptionHandler(BindException.class)
    String invalidForm(BindException exception, HttpServletRequest request) {
        FieldError field = exception.getFieldError();
        return redirectWithError(request, field == null || field.isBindingFailure()
                ? "请检查表单中的输入" : field.getDefaultMessage());
    }

    @ExceptionHandler({MethodArgumentTypeMismatchException.class, ServletRequestBindingException.class})
    String invalidParameter(HttpServletRequest request) {
        return redirectWithError(request, "请求参数无效，请检查输入");
    }

    private String redirectWithError(HttpServletRequest request, String message) {
        RequestContextUtils.getOutputFlashMap(request).put("errorMessage", message);
        String route = request.getRequestURI().substring(request.getContextPath().length());
        String referer = "POST".equals(request.getMethod()) ? localReferer(request) : null;
        return "redirect:" + (referer == null ? fallback(route, request.getMethod()) : referer);
    }

    private String localReferer(HttpServletRequest request) {
        String header = request.getHeader("Referer");
        if (header == null) {
            return null;
        }
        try {
            URI uri = URI.create(header);
            String path = uri.getRawPath();
            String context = request.getContextPath();
            if (!request.getServerName().equalsIgnoreCase(uri.getHost()) || path == null
                    || !path.startsWith(context + "/")) {
                return null;
            }
            String local = path.substring(context.length());
            if (local.startsWith("//") || !local.matches("/[a-zA-Z0-9/_-]*")) {
                return null;
            }
            return uri.getRawQuery() == null ? local : local + "?" + uri.getRawQuery();
        } catch (IllegalArgumentException exception) {
            return null;
        }
    }

    private String fallback(String route, String method) {
        if (route.equals("/my/books") && "POST".equals(method)) {
            return "/my/books/new";
        }
        if (route.startsWith("/my/books")) {
            return "/my/books";
        }
        if (route.startsWith("/admin/")) {
            String[] segments = route.split("/");
            return switch (segments[2]) {
                case "books", "categories", "reports", "users" -> "/admin/" + segments[2];
                default -> "/admin";
            };
        }
        if (route.startsWith("/exchanges") || route.startsWith("/reports")) {
            return "/exchanges";
        }
        if (route.startsWith("/profile")) {
            return "/profile";
        }
        return route.equals("/register") && "POST".equals(method) ? "/register" : "/";
    }
}
