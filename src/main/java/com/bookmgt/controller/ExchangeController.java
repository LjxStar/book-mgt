package com.bookmgt.controller;

import static com.bookmgt.utils.SecurityUtils.id;

import com.bookmgt.common.BizException;
import com.bookmgt.common.enums.BookStatus;
import com.bookmgt.service.BookService;
import com.bookmgt.service.ExchangeService;
import com.bookmgt.vo.BookView;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.servlet.mvc.support.RedirectAttributes;

@Controller
@RequestMapping("/exchanges")
@RequiredArgsConstructor
public class ExchangeController {
    private final BookService books;
    private final ExchangeService exchanges;

    @GetMapping
    String list(@RequestParam(defaultValue = "received") String tab, @RequestParam(defaultValue = "1") long page,
                Model model) {
        boolean received = !"sent".equals(tab);
        model.addAttribute("exchanges", exchanges.list(id(), received, page));
        model.addAttribute("tab", received ? "received" : "sent");
        return "exchange-list";
    }

    @GetMapping("/new")
    String newExchange(@RequestParam long targetBookId, Model model) {
        long userId = id();
        BookView target = books.detail(targetBookId);
        if (target.getOwnerId() == userId || target.getStatus() != BookStatus.AVAILABLE) {
            throw new BizException("这本书当前无法申请交换");
        }
        model.addAttribute("targetBook", target);
        model.addAttribute("availableBooks", books.available(userId));
        return "exchange-form";
    }

    @PostMapping
    String apply(@RequestParam long targetBookId, @RequestParam long applicantBookId,
                 @RequestParam(defaultValue = "") String remark, RedirectAttributes flash) {
        exchanges.apply(id(), targetBookId, applicantBookId, remark);
        flash.addFlashAttribute("successMessage", "已发送交换申请");
        return "redirect:/exchanges?tab=sent";
    }

    @PostMapping("/{exchangeId}/{action:accept|reject|withdraw|confirm|cancel}")
    String action(@PathVariable long exchangeId, @PathVariable String action,
                  @RequestParam(defaultValue = "received") String tab, RedirectAttributes flash) {
        long userId = id();
        String message = switch (action) {
            case "accept" -> {
                exchanges.accept(userId, exchangeId);
                yield "已同意交换，请联系对方安排交接";
            }
            case "reject" -> {
                exchanges.reject(userId, exchangeId);
                yield "已拒绝交换申请";
            }
            case "withdraw" -> {
                exchanges.withdraw(userId, exchangeId);
                yield "已撤回交换申请";
            }
            case "confirm" -> {
                exchanges.confirm(userId, exchangeId);
                yield "交接确认已记录";
            }
            case "cancel" -> {
                exchanges.cancel(userId, exchangeId);
                yield "已取消交接";
            }
            default -> throw new BizException("无效的交换操作");
        };
        flash.addFlashAttribute("successMessage", message);
        return "redirect:/exchanges?tab=" + ("sent".equals(tab) ? "sent" : "received");
    }
}
