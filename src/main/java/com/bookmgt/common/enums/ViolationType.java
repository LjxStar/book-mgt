package com.bookmgt.common.enums;

import lombok.Getter;
import lombok.RequiredArgsConstructor;

@Getter
@RequiredArgsConstructor
public enum ViolationType {
    PROHIBITED_CONTENT("违禁内容"), FALSE_INFORMATION("虚假信息"), ABUSE("辱骂攻击"),
    PIRACY("侵权盗版"), OTHER("其他");

    private final String label;
}
