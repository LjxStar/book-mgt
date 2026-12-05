package com.bookmgt.service;

import com.bookmgt.common.enums.RoleName;
import com.bookmgt.mapper.BookMapper;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Propagation;
import org.springframework.transaction.annotation.Transactional;

@Component
@RequiredArgsConstructor
public class BookWorkflowLock {
    private final BookMapper books;

    @Transactional(propagation = Propagation.MANDATORY)
    public void lock() {
        // A single seeded row orders transactions that touch books, exchanges, categories and bans.
        if (books.lockWorkflow(RoleName.ROLE_USER) == null) {
            throw new IllegalStateException("缺少 ROLE_USER 初始化记录，请执行数据库脚本");
        }
    }
}
