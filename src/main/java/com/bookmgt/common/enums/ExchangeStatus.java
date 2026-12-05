package com.bookmgt.common.enums;

import lombok.Getter;
import lombok.RequiredArgsConstructor;

@Getter
@RequiredArgsConstructor
public enum ExchangeStatus {
    PENDING("待确认"), HANDOVER("交接中"), COMPLETED("已完成"), REJECTED("已拒绝"),
    CANCELLED("已取消"), EXPIRED("已失效");

    private final String label;
}
