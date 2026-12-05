package com.bookmgt.service;

import com.bookmgt.common.PageResult;
import com.bookmgt.common.enums.TargetType;
import com.bookmgt.entity.BookExchange;
import com.bookmgt.vo.ExchangeView;

/**
 * 交换业务：申请、同意、拒绝、撤回、交接确认与超时失效。
 */
public interface ExchangeService {

    PageResult<ExchangeView> list(long userId, boolean received, long page);

    long actionCount(long userId);

    long countActive();

    long countActiveForBook(long bookId);

    BookExchange findRequired(long id);

    void apply(long applicantId, long targetBookId, long applicantBookId, String remark);

    void accept(long userId, long exchangeId);

    void reject(long userId, long exchangeId);

    void withdraw(long userId, long exchangeId);

    void confirm(long userId, long exchangeId);

    void cancel(long userId, long exchangeId);

    void expireForTargetBook(long bookId, long actorId, String reason);

    void expirePendingForUser(long userId, long actorId);

    void cancelForReport(TargetType targetType, long targetId, long actorId);

    /**
     * 扫描超时未处理的申请并置为失效，由定时任务调用。
     */
    void expireOverdue();
}
