package com.bookmgt.entity;

import com.baomidou.mybatisplus.annotation.TableField;
import com.baomidou.mybatisplus.annotation.TableName;
import lombok.Getter;
import lombok.Setter;

@Getter
@Setter
@TableName("`user`")
public class User extends AuditedEntity {
    private String username;
    private String password;
    private String phone;
    private String email;
    private String avatar;
    private Boolean enabled;
    private Integer violationCount;
    @TableField(exist = false)
    private boolean admin;
}
