package com.bookmgt.service;

import com.bookmgt.common.PageResult;
import com.bookmgt.common.enums.ReportStatus;
import com.bookmgt.common.enums.TargetType;
import com.bookmgt.common.enums.ViolationType;
import com.bookmgt.entity.ViolationReport;
import org.springframework.web.multipart.MultipartFile;

/**
 * 举报业务：用户提交举报、管理员记录违规与审核处置。
 */
public interface ReportService {

    void submit(long reporterId, TargetType targetType, long targetId, ViolationType violationType,
                String description, MultipartFile evidence);

    void record(long actorId, TargetType targetType, long targetId, ViolationType violationType,
                String description, MultipartFile evidence, String result, boolean offShelf,
                boolean cancel, boolean strike, boolean ban);

    void review(long actorId, long reportId, boolean approved, String result, String rejectReason,
                boolean offShelf, boolean cancel, boolean strike, boolean ban);

    PageResult<ViolationReport> search(ReportStatus status, long page);

    long pendingCount();
}
