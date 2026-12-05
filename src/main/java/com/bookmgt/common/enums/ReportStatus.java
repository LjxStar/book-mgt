package com.bookmgt.common.enums;

import lombok.Getter;
import lombok.RequiredArgsConstructor;

@Getter
@RequiredArgsConstructor
public enum ReportStatus {
    PENDING("待处理"), APPROVED("已通过"), REJECTED("已驳回");

    private final String label;
}
