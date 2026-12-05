package com.bookmgt.entity;

import com.baomidou.mybatisplus.annotation.TableName;
import com.bookmgt.common.enums.ExchangeStatus;
import lombok.Data;
import lombok.EqualsAndHashCode;

import java.time.LocalDateTime;

@Data
@EqualsAndHashCode(callSuper = true)
@TableName("book_exchange")
public class BookExchange extends AuditedEntity {
    private Long applicantId;
    private Long applicantBookId;
    private Long ownerId;
    private Long targetBookId;
    private ExchangeStatus status;
    private Integer applicantConfirmed;
    private Integer ownerConfirmed;
    private String remark;
    private LocalDateTime expireAt;
    private LocalDateTime completedAt;
    private String cancelReason;
}
