package com.bookmgt.common.enums;

import lombok.Getter;
import lombok.RequiredArgsConstructor;

@Getter
@RequiredArgsConstructor
public enum BookStatus {
    AVAILABLE("可交换"), EXCHANGING("交换中"), TRADED("已交易"), OFF_SHELF("下架中");

    private final String label;
}
