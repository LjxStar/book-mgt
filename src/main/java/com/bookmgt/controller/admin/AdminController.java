package com.bookmgt.controller.admin;

import static com.bookmgt.utils.SecurityUtils.id;

import com.bookmgt.common.BizException;
import com.bookmgt.common.enums.BookStatus;
import com.bookmgt.common.enums.ReportStatus;
import com.bookmgt.common.enums.TargetType;
import com.bookmgt.common.enums.ViolationType;
import com.bookmgt.service.BookService;
import com.bookmgt.service.CategoryService;
import com.bookmgt.service.ExchangeService;
import com.bookmgt.service.ReportService;
import com.bookmgt.service.UserService;
import lombok.Data;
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
@RequestMapping("/admin")
@RequiredArgsConstructor
public class AdminController {
    private final UserService users;
    private final BookService books;
    private final CategoryService categories;
    private final ExchangeService exchanges;
    private final ReportService reports;

    @GetMapping
    String dashboard(Model model) {
        model.addAttribute("userCount", users.count());
        model.addAttribute("bookCount", books.count());
        model.addAttribute("pendingReportCount", reports.pendingCount());
        model.addAttribute("activeExchangeCount", exchanges.countActive());
        return "admin/index";
    }

    @GetMapping("/categories")
    String categoryList(Model model) {
        model.addAttribute("categories", categories.list());
        return "admin/category";
    }

    @PostMapping("/categories")
    String saveCategory(@RequestParam(required = false, name = "id") Long categoryId, @RequestParam String name,
                        @RequestParam(defaultValue = "0") Integer sort,
                        @RequestParam(defaultValue = "") String description, RedirectAttributes flash) {
        categories.save(categoryId, name, sort, description, id());
        flash.addFlashAttribute("successMessage", "分类已保存");
        return "redirect:/admin/categories";
    }

    @PostMapping("/categories/{categoryId}/delete")
    String deleteCategory(@PathVariable long categoryId, RedirectAttributes flash) {
        categories.delete(categoryId, id());
        flash.addFlashAttribute("successMessage", "分类已删除");
        return "redirect:/admin/categories";
    }

    @GetMapping("/users")
    String userList(@RequestParam(defaultValue = "") String keyword, @RequestParam(defaultValue = "1") long page,
                    Model model) {
        model.addAttribute("users", users.search(keyword, page));
        model.addAttribute("keyword", keyword);
        return "admin/user";
    }

    @PostMapping("/users/{userId}/{action:ban|unban|grant-admin|revoke-admin|delete}")
    String userAction(@PathVariable long userId, @PathVariable String action, RedirectAttributes flash) {
        long actorId = id();
        String message = switch (action) {
            case "ban" -> {
                users.setEnabled(actorId, userId, false);
                yield "用户已封禁";
            }
            case "unban" -> {
                users.setEnabled(actorId, userId, true);
                yield "用户已解封";
            }
            case "grant-admin" -> {
                users.setAdmin(actorId, userId, true);
                yield "已授予管理员角色";
            }
            case "revoke-admin" -> {
                users.setAdmin(actorId, userId, false);
                yield "已撤销管理员角色";
            }
            case "delete" -> {
                users.delete(actorId, userId);
                yield "用户已删除";
            }
            default -> throw new BizException("无效的用户操作");
        };
        flash.addFlashAttribute("successMessage", message);
        return "redirect:/admin/users";
    }

    @GetMapping("/books")
    String bookList(@RequestParam(defaultValue = "") String keyword, @RequestParam(required = false) BookStatus status,
                    @RequestParam(defaultValue = "1") long page, Model model) {
        model.addAttribute("books", books.adminList(keyword, status, page));
        model.addAttribute("keyword", keyword);
        model.addAttribute("status", status == null ? "" : status.name());
        return "admin/book";
    }

    @PostMapping("/books/{bookId}/off-shelf")
    String offShelfBook(@PathVariable long bookId, RedirectAttributes flash) {
        books.adminOffShelf(bookId, id());
        flash.addFlashAttribute("successMessage", "书籍已强制下架");
        return "redirect:/admin/books";
    }

    @GetMapping("/reports")
    String reportList(@RequestParam(required = false) ReportStatus status,
                      @RequestParam(defaultValue = "1") long page, Model model) {
        model.addAttribute("reports", reports.search(status, page));
        model.addAttribute("status", status == null ? "" : status.name());
        return "admin/report";
    }

    @GetMapping("/reports/new")
    String reportForm(Model model) {
        model.addAttribute("targetTypes", TargetType.values());
        model.addAttribute("violationTypes", ViolationType.values());
        return "admin/report-form";
    }

    @PostMapping("/reports")
    String recordReport(@RequestParam TargetType targetType, @RequestParam long targetId,
                        @RequestParam ViolationType violationType, @RequestParam String description,
                        @RequestParam(required = false) MultipartFile evidence, @RequestParam String result,
                        @ModelAttribute ModerationActions actions, RedirectAttributes flash) {
        reports.record(id(), targetType, targetId, violationType, description, evidence, result,
                actions.offShelf, actions.cancel, actions.strike, actions.ban);
        flash.addFlashAttribute("successMessage", "违规记录已保存并处理");
        return "redirect:/admin/reports";
    }

    @PostMapping("/reports/{reportId}/review")
    String reviewReport(@PathVariable long reportId, @RequestParam boolean approved,
                        @RequestParam(defaultValue = "") String result,
                        @RequestParam(defaultValue = "") String rejectReason,
                        @ModelAttribute ModerationActions actions, RedirectAttributes flash) {
        reports.review(id(), reportId, approved, result, rejectReason,
                actions.offShelf, actions.cancel, actions.strike, actions.ban);
        flash.addFlashAttribute("successMessage", approved ? "举报已审核通过" : "举报已驳回");
        return "redirect:/admin/reports";
    }

    @Data
    public static class ModerationActions {
        private boolean offShelf;
        private boolean cancel;
        private boolean strike;
        private boolean ban;
    }
}
