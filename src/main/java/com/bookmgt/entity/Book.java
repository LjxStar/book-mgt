package com.bookmgt.entity;

import com.baomidou.mybatisplus.annotation.TableName;
import com.bookmgt.common.enums.BookStatus;
import lombok.Data;
import lombok.EqualsAndHashCode;

@Data
@EqualsAndHashCode(callSuper = true)
@TableName("book")
public class Book extends AuditedEntity {
    private String title;
    private String author;
    private Long categoryId;
    private Integer conditionLevel;
    private String coverUrl;
    private String description;
    private BookStatus status;
    private Long ownerId;
}
