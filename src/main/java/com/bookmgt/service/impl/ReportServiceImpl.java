package com.bookmgt.service.impl;

import com.baomidou.mybatisplus.core.toolkit.Wrappers;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.bookmgt.common.BizException;
import com.bookmgt.common.PageResult;
import com.bookmgt.common.enums.BookStatus;
import com.bookmgt.common.enums.ReportStatus;
import com.bookmgt.common.enums.TargetType;
import com.bookmgt.common.enums.ViolationType;
import com.bookmgt.entity.Book;
import com.bookmgt.entity.BookExchange;
import com.bookmgt.entity.ViolationReport;
import com.bookmgt.mapper.ViolationReportMapper;
import java.time.LocalDateTime;
import java.util.Objects;

import com.bookmgt.service.BookService;
import com.bookmgt.service.BookWorkflowLock;
import com.bookmgt.service.ExchangeService;
import com.bookmgt.service.FileStorageService;
import com.bookmgt.service.ReportService;
import com.bookmgt.service.UserService;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.multipart.MultipartFile;

@Service
@RequiredArgsConstructor
public class ReportServiceImpl implements ReportService {
    private static final int PAGE_SIZE = 15;

    private final ViolationReportMapper reports;
    private final UserService users;
    private final BookService books;
    private final ExchangeService exchanges;
    private final FileStorageService files;
    private final BookWorkflowLock workflow;

    @Transactional
    public void submit(long reporterId, TargetType targetType, long targetId, ViolationType violationType,
                       String description, MultipartFile evidence) {
        workflow.lock();
        if (!Boolean.TRUE.equals(users.find(reporterId).getEnabled())) {
            throw new BizException("账号已被封禁");
        }
        resolveTarget(targetType, targetId, reporterId);
        if (reports.exists(Wrappers.<ViolationReport>lambdaQuery()
                .eq(ViolationReport::getReporterId, reporterId).eq(ViolationReport::getTargetType, targetType)
                .eq(ViolationReport::getTargetId, targetId).eq(ViolationReport::getStatus, ReportStatus.PENDING))) {
            throw new BizException("你已举报过，请等待处理");
        }
        ViolationReport report = create(targetType, targetId, violationType, description, evidence, reporterId);
        report.setReporterId(reporterId);
        report.setStatus(ReportStatus.PENDING);
        reports.insert(report);
    }

    @Transactional
    public void record(long actorId, TargetType targetType, long targetId, ViolationType violationType,
                       String description, MultipartFile evidence, String result, boolean offShelf,
                       boolean cancel, boolean strike, boolean ban) {
        workflow.lock();
        users.requireAdministrator(actorId);
        String handleResult = requireText(result, 500, "处置结果");
        ReportTarget target = resolveTarget(targetType, targetId, null);
        ViolationReport report = create(targetType, targetId, violationType, description, evidence, actorId);
        report.setStatus(ReportStatus.APPROVED);
        report.setHandlerId(actorId);
        report.setHandleAt(LocalDateTime.now());
        report.setHandleResult(handleResult);
        applyActions(report, target, actorId, offShelf, cancel, strike, ban);
        reports.insert(report);
    }

    @Transactional
    public void review(long actorId, long reportId, boolean approved, String result, String rejectReason,
                       boolean offShelf, boolean cancel, boolean strike, boolean ban) {
        workflow.lock();
        users.requireAdministrator(actorId);
        ViolationReport report = reports.selectById(reportId);
        if (report == null) {
            throw new BizException("举报记录不存在");
        }
        if (report.getStatus() != ReportStatus.PENDING) {
            throw new BizException("该举报已处理");
        }
        if (approved) {
            report.setStatus(ReportStatus.APPROVED);
            report.setHandleResult(requireText(result, 500, "处置结果"));
            if (offShelf || cancel || strike || ban) {
                ReportTarget target = resolveTarget(report.getTargetType(), report.getTargetId(), report.getReporterId());
                applyActions(report, target, actorId, offShelf, cancel, strike, ban);
            }
        } else {
            report.setStatus(ReportStatus.REJECTED);
            report.setRejectReason(requireText(rejectReason, 255, "驳回理由"));
        }
        report.setHandlerId(actorId);
        report.setHandleAt(LocalDateTime.now());
        report.setUpdateUser(actorId);
        reports.updateById(report);
    }

    public PageResult<ViolationReport> search(ReportStatus status, long page) {
        var query = Wrappers.<ViolationReport>lambdaQuery()
            .eq(status != null, ViolationReport::getStatus, status)
            .orderByDesc(ViolationReport::getCreateAt, ViolationReport::getId);
        Page<ViolationReport> result = reports.selectPage(Page.of(Math.max(1, page), PAGE_SIZE), query);
        return new PageResult<>(result.getRecords(), result.getTotal(), result.getCurrent(), result.getSize());
    }

    public long pendingCount() {
        return reports.selectCount(Wrappers.<ViolationReport>lambdaQuery()
            .eq(ViolationReport::getStatus, ReportStatus.PENDING));
    }

    private ViolationReport create(TargetType targetType, long targetId, ViolationType violationType,
                                   String description, MultipartFile evidence, long actorId) {
        if (violationType == null) {
            throw new BizException("请选择违规类型");
        }
        ViolationReport report = new ViolationReport();
        report.setTargetType(targetType);
        report.setTargetId(targetId);
        report.setViolationType(violationType);
        report.setDescription(requireText(description, 500, "举报描述"));
        report.setCreateUser(actorId);
        report.setUpdateUser(actorId);
        if (evidence != null && !evidence.isEmpty()) {
            report.setEvidenceUrl(files.upload(evidence, "evidence"));
        }
        return report;
    }

    private ReportTarget resolveTarget(TargetType type, long id, Long reporterId) {
        if (type == null || id <= 0) {
            throw new BizException("举报对象无效");
        }
        if (type == TargetType.BOOK) {
            Book book = books.findRequired(id);
            return new ReportTarget(book.getOwnerId(), book.getId());
        }
        BookExchange exchange = exchanges.findRequired(id);
        if (Objects.equals(reporterId, exchange.getApplicantId())) {
            return new ReportTarget(exchange.getOwnerId(), exchange.getTargetBookId());
        }
        if (reporterId == null || Objects.equals(reporterId, exchange.getOwnerId())) {
            return new ReportTarget(exchange.getApplicantId(), exchange.getApplicantBookId());
        }
        throw new BizException("只能举报自己参与的交换");
    }

    private void applyActions(ViolationReport report, ReportTarget target, long actorId, boolean offShelf,
                              boolean cancel, boolean strike, boolean ban) {
        if (cancel) {
            exchanges.cancelForReport(report.getTargetType(), report.getTargetId(), actorId);
        }
        if (offShelf && books.findRequired(target.bookId()).getStatus() == BookStatus.AVAILABLE) {
            books.adminOffShelf(target.bookId(), actorId);
        }
        if (strike) {
            users.incrementViolationCount(actorId, target.userId());
        }
        if (ban) {
            users.setEnabled(actorId, target.userId(), false);
        }
    }

    private static String requireText(String input, int maxLength, String label) {
        String value = input == null ? "" : input.strip();
        if (value.isEmpty() || value.length() > maxLength) {
            throw new BizException(label + "须为 1–" + maxLength + " 个字符");
        }
        return value;
    }

    private record ReportTarget(long userId, long bookId) {
    }
}
