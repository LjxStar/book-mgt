package com.bookmgt.controller;

import static com.bookmgt.utils.SecurityUtils.id;

import com.bookmgt.common.BizException;
import com.bookmgt.common.enums.TargetType;
import com.bookmgt.common.enums.ViolationType;
import com.bookmgt.entity.BookExchange;
import com.bookmgt.service.BookService;
import com.bookmgt.service.ExchangeService;
import com.bookmgt.service.ReportService;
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
@RequestMapping("/reports")
@RequiredArgsConstructor
public class ReportController {
    private final BookService books;
    private final ExchangeService exchanges;
    private final ReportService reports;

    @GetMapping("/new")
    String reportForm(@RequestParam TargetType targetType, @RequestParam long targetId, Model model) {
        String label;
        if (targetType == TargetType.BOOK) {
            label = books.detail(targetId).getTitle();
        } else {
            BookExchange exchange = exchanges.findRequired(targetId);
            if (exchange.getOwnerId() != id() && exchange.getApplicantId() != id()) {
                throw new BizException("只能举报自己参与的交换");
            }
            label = "交换记录 #" + targetId;
        }
        model.addAttribute("targetType", targetType);
        model.addAttribute("targetId", targetId);
        model.addAttribute("targetLabel", label);
        model.addAttribute("violationTypes", ViolationType.values());
        return "report-form";
    }

    @PostMapping
    String submit(@RequestParam TargetType targetType, @RequestParam long targetId,
                  @RequestParam ViolationType violationType, @RequestParam String description,
                  @RequestParam(required = false) MultipartFile evidence, RedirectAttributes flash) {
        reports.submit(id(), targetType, targetId, violationType, description, evidence);
        flash.addFlashAttribute("successMessage", "举报已提交，等待管理员处理");
        return targetType == TargetType.BOOK ? "redirect:/books/" + targetId : "redirect:/exchanges";
    }
}
