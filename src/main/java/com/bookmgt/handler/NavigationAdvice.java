package com.bookmgt.handler;

import static com.bookmgt.utils.SecurityUtils.getCurrentUser;

import com.bookmgt.security.UserPrincipal;
import com.bookmgt.service.ExchangeService;
import com.bookmgt.service.ReportService;
import com.bookmgt.service.UserService;
import jakarta.servlet.http.HttpServletRequest;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.web.bind.annotation.ControllerAdvice;
import org.springframework.web.bind.annotation.ModelAttribute;

@ControllerAdvice(basePackages = "com.bookmgt.controller", annotations = Controller.class)
@RequiredArgsConstructor
public class NavigationAdvice {
    private final UserService users;
    private final ExchangeService exchanges;
    private final ReportService reports;

    @ModelAttribute
    void navigation(Model model, HttpServletRequest request) {
        UserPrincipal principal = getCurrentUser();
        if (principal == null || !"GET".equals(request.getMethod())) {
            return;
        }
        long userId = principal.getId();
        model.addAttribute("currentUser", users.find(userId));
        model.addAttribute("menus", users.menus(userId));
        model.addAttribute("exchangeBadge", exchanges.actionCount(userId));
        if (users.isAdmin(userId)) {
            model.addAttribute("reportBadge", reports.pendingCount());
        }
    }
}
