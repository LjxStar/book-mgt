package com.bookmgt.common.enums;

import com.baomidou.mybatisplus.annotation.EnumValue;
import lombok.Getter;
import lombok.RequiredArgsConstructor;

import java.util.Arrays;

@Getter
@RequiredArgsConstructor
public enum ConditionLevel {
    NEW(5, "全新"), LIKE_NEW(4, "九成新"), GOOD(3, "八成新"),
    FAIR(2, "七成新"), WORN(1, "六成新及以下");

    @EnumValue
    private final int value;
    private final String label;

    public int getCode() { return value; }

    public static ConditionLevel fromValue(int value) {
        return Arrays.stream(values()).filter(item -> item.value == value).findFirst()
                .orElseThrow(() -> new IllegalArgumentException("请选择正确的成色"));
    }
}
