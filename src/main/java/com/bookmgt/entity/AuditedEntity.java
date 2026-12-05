package com.bookmgt.entity;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableLogic;
import lombok.Data;

import java.io.Serializable;
import java.time.LocalDateTime;

@Data
public abstract class AuditedEntity implements Serializable {
    @TableId(type = IdType.AUTO)
    private Long id;
    private Long createUser;
    private LocalDateTime createAt;
    private Long updateUser;
    private LocalDateTime updateTime;

    @TableLogic
    private Integer deleted;
}
