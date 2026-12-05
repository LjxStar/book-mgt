package com.bookmgt.entity;

import com.baomidou.mybatisplus.annotation.TableName;
import lombok.Getter;
import lombok.Setter;

@Getter
@Setter
@TableName("menu")
public class Menu extends AuditedEntity {
    private String menuName;
    private String path;
    private String permCode;
    private Long parentId;
    private Integer sort;
    private String icon;
    private Boolean visible;
}
