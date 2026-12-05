package com.bookmgt.entity;

import com.baomidou.mybatisplus.annotation.TableName;
import com.bookmgt.common.enums.ReportStatus;
import com.bookmgt.common.enums.TargetType;
import com.bookmgt.common.enums.ViolationType;
import java.time.LocalDateTime;
import lombok.Getter;
import lombok.Setter;

@Getter
@Setter
@TableName("violation_report")
public class ViolationReport extends AuditedEntity {
    private Long reporterId;
    private TargetType targetType;
    private Long targetId;
    private ViolationType violationType;
    private String description;
    private String evidenceUrl;
    private ReportStatus status;
    private Long handlerId;
    private String handleResult;
    private String rejectReason;
    private LocalDateTime handleAt;
}
