package com.bookmgt.common.enums;

import lombok.Getter;
import lombok.RequiredArgsConstructor;

@Getter
@RequiredArgsConstructor
public enum TargetType {
    BOOK("书籍"), EXCHANGE("交换记录");

    private final String label;
}
