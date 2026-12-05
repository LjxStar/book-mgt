package com.bookmgt.common.enums;

import lombok.Getter;
import lombok.RequiredArgsConstructor;

@Getter
@RequiredArgsConstructor
public enum RoleName {
    ROLE_USER("普通用户"), ROLE_ADMIN("管理员");

    private final String label;
}
