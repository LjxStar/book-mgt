package com.bookmgt.controller;

import static com.bookmgt.utils.SecurityUtils.getCurrentUser;

import com.bookmgt.entity.User;
import com.bookmgt.service.UserService;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Controller;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.servlet.mvc.support.RedirectAttributes;

@Controller
@RequiredArgsConstructor
public class AuthController {
    private final UserService users;

    @GetMapping("/login")
    String login() {
        return getCurrentUser() == null ? "login" : "redirect:/";
    }

    @GetMapping("/register")
    String registerForm() {
        return getCurrentUser() == null ? "register" : "redirect:/";
    }

    @PostMapping("/register")
    String register(@RequestParam String username, @RequestParam String phone,
                    @RequestParam String password, @RequestParam String confirmation,
                    HttpServletRequest request, HttpServletResponse response, RedirectAttributes flash) {
        if (getCurrentUser() == null) {
            User user = users.register(username, phone, password, confirmation);
            users.authenticate(user.getUsername(), password, request, response);
            flash.addFlashAttribute("successMessage", "注册成功，欢迎加入书籍交换");
        }
        return "redirect:/";
    }

}
