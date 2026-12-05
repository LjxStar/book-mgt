package com.bookmgt.controller;

import static com.bookmgt.utils.SecurityUtils.id;

import com.bookmgt.service.UserService;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.multipart.MultipartFile;
import org.springframework.web.servlet.mvc.support.RedirectAttributes;

@Controller
@RequestMapping("/profile")
@RequiredArgsConstructor
public class ProfileController {
    private final UserService users;

    @GetMapping
    String profile(Model model) {
        model.addAttribute("user", users.find(id()));
        return "profile";
    }

    @PostMapping
    String update(@RequestParam String phone, @RequestParam(defaultValue = "") String email,
                  @RequestParam(required = false) MultipartFile avatar, RedirectAttributes flash) {
        users.updateProfile(id(), phone, email, avatar);
        flash.addFlashAttribute("successMessage", "个人资料已保存");
        return "redirect:/profile";
    }

    @PostMapping("/password")
    String password(@RequestParam String oldPassword, @RequestParam String password,
                    @RequestParam String confirmation, RedirectAttributes flash) {
        users.changePassword(id(), oldPassword, password, confirmation);
        flash.addFlashAttribute("successMessage", "密码已更新");
        return "redirect:/profile";
    }
}
