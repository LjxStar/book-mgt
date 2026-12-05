package com.bookmgt.controller;

import static com.bookmgt.utils.SecurityUtils.getCurrentUser;

import com.bookmgt.security.UserPrincipal;
import com.bookmgt.service.BookService;
import com.bookmgt.service.CategoryService;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestParam;

@Controller
@RequiredArgsConstructor
public class HallController {
    private final BookService books;
    private final CategoryService categories;

    @GetMapping("/")
    String hall(@RequestParam(defaultValue = "") String keyword,
                @RequestParam(required = false) Long categoryId,
                @RequestParam(required = false) Integer conditionLevel,
                @RequestParam(defaultValue = "newest") String sort,
                @RequestParam(defaultValue = "1") long page, Model model) {
        UserPrincipal principal = getCurrentUser();
        model.addAttribute("books", books.hall(keyword, categoryId, conditionLevel, sort, page,
                principal == null ? null : principal.getId()));
        model.addAttribute("categories", categories.list());
        model.addAttribute("keyword", keyword);
        model.addAttribute("categoryId", categoryId);
        model.addAttribute("conditionLevel", conditionLevel);
        model.addAttribute("sort", sort);
        return "hall";
    }

    @GetMapping("/books/{id}")
    String detail(@PathVariable long id, Model model) {
        model.addAttribute("book", books.detail(id));
        return "book-detail";
    }
}
