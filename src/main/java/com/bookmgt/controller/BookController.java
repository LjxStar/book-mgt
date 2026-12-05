package com.bookmgt.controller;

import static com.bookmgt.utils.SecurityUtils.id;

import com.bookmgt.common.BizException;
import com.bookmgt.common.enums.BookStatus;
import com.bookmgt.dto.BookForm;
import com.bookmgt.service.BookService;
import com.bookmgt.service.CategoryService;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.ModelAttribute;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.multipart.MultipartFile;
import org.springframework.web.servlet.mvc.support.RedirectAttributes;

@Controller
@RequestMapping("/my/books")
@RequiredArgsConstructor
public class BookController {
    private final BookService books;
    private final CategoryService categories;

    @GetMapping
    String shelf(@RequestParam(required = false) BookStatus status, Model model) {
        model.addAttribute("books", books.shelf(id(), status));
        model.addAttribute("status", status == null ? "" : status.name());
        return "my-books";
    }

    @GetMapping("/new")
    String newBook(Model model) {
        model.addAttribute("book", null);
        model.addAttribute("categories", categories.list());
        return "book-form";
    }

    @GetMapping("/{bookId}/edit")
    String editForm(@PathVariable long bookId, Model model) {
        model.addAttribute("book", books.requireEditable(id(), bookId));
        model.addAttribute("categories", categories.list());
        return "book-form";
    }

    @PostMapping
    String publish(@Valid @ModelAttribute BookForm form, @RequestParam(required = false) MultipartFile cover,
                   RedirectAttributes flash) {
        books.publish(id(), form, cover);
        flash.addFlashAttribute("successMessage", "书籍发布成功");
        return "redirect:/my/books";
    }

    @PostMapping("/{bookId}/edit")
    String edit(@PathVariable long bookId, @Valid @ModelAttribute BookForm form,
                @RequestParam(required = false) MultipartFile cover, RedirectAttributes flash) {
        books.edit(id(), bookId, form, cover);
        flash.addFlashAttribute("successMessage", "书籍已更新");
        return "redirect:/my/books";
    }

    @PostMapping("/{bookId}/{action:on-shelf|off-shelf|delete}")
    String changeShelf(@PathVariable long bookId, @PathVariable String action, RedirectAttributes flash) {
        String message = switch (action) {
            case "on-shelf" -> {
                books.setOnShelf(id(), bookId, true);
                yield "书籍已上架";
            }
            case "off-shelf" -> {
                books.setOnShelf(id(), bookId, false);
                yield "书籍已下架";
            }
            case "delete" -> {
                books.delete(id(), bookId);
                yield "书籍已删除";
            }
            default -> throw new BizException("无效的书籍操作");
        };
        flash.addFlashAttribute("successMessage", message);
        return "redirect:/my/books";
    }
}
