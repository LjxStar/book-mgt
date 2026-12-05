package com.bookmgt.service.impl;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.baomidou.mybatisplus.core.toolkit.Wrappers;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.bookmgt.common.BizException;
import com.bookmgt.common.PageResult;
import com.bookmgt.common.enums.BookStatus;
import com.bookmgt.common.enums.ExchangeStatus;
import com.bookmgt.common.enums.TargetType;
import com.bookmgt.entity.Book;
import com.bookmgt.entity.BookExchange;
import com.bookmgt.mapper.BookExchangeMapper;
import com.bookmgt.mapper.BookMapper;
import com.bookmgt.service.BookWorkflowLock;
import com.bookmgt.service.ExchangeService;
import com.bookmgt.vo.ExchangeView;
import lombok.RequiredArgsConstructor;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDateTime;
import java.util.List;

@Service
@RequiredArgsConstructor
public class ExchangeServiceImpl implements ExchangeService {
    private static final List<ExchangeStatus> ACTIVE = List.of(ExchangeStatus.PENDING, ExchangeStatus.HANDOVER);
    private static final int PAGE_SIZE = 12;
    private static final int EXPIRY_DAYS = 7;

    private final BookMapper books;
    private final BookExchangeMapper exchanges;
    private final BookWorkflowLock workflowLock;

    public PageResult<ExchangeView> list(long userId, boolean received, long page) {
        Page<ExchangeView> result = exchanges.selectExchangePage(Page.of(Math.max(page, 1), PAGE_SIZE), userId, received);
        return new PageResult<>(result.getRecords(), result.getTotal(), result.getCurrent(), result.getSize());
    }

    public long actionCount(long userId) {
        return exchanges.countActions(userId);
    }

    public long countActive() {
        return exchanges.selectCount(activeQuery());
    }

    public long countActiveForBook(long bookId) {
        return exchanges.selectCount(activeQuery().and(query -> query.eq(BookExchange::getTargetBookId, bookId)
                .or().eq(BookExchange::getApplicantBookId, bookId)));
    }

    public BookExchange findRequired(long id) {
        BookExchange exchange = exchanges.selectById(id);
        if (exchange == null) {
            throw new BizException("交换申请不存在");
        }
        return exchange;
    }

    @Transactional
    public void apply(long applicantId, long targetBookId, long applicantBookId, String remark) {
        workflowLock.lock();
        Book target = requireBook(targetBookId);
        Book offered = requireBook(applicantBookId);
        if (target.getOwnerId() == applicantId) {
            throw new BizException("不能申请交换自己发布的书籍");
        }
        if (offered.getOwnerId() != applicantId) {
            throw new BizException("只能使用自己发布的书籍申请交换");
        }
        if (target.getStatus() != BookStatus.AVAILABLE) {
            throw new BizException("目标书籍当前不可交换");
        }
        if (offered.getStatus() != BookStatus.AVAILABLE) {
            throw new BizException("你提供的书籍当前不可交换");
        }
        requireEnabled(applicantId);
        requireEnabled(target.getOwnerId());
        if (exchanges.exists(pendingForTarget(targetBookId).eq(BookExchange::getApplicantId, applicantId))) {
            throw new BizException("你已申请过这本书，请等待发布人处理");
        }
        if (exchanges.exists(activeQuery().eq(BookExchange::getApplicantBookId, applicantBookId))) {
            throw new BizException("你提供的书籍已被其他交换申请占用");
        }
        if (remark != null && remark.length() > 255) {
            throw new BizException("交换留言不能超过 255 字");
        }

        BookExchange exchange = new BookExchange();
        LocalDateTime now = LocalDateTime.now();
        exchange.setApplicantId(applicantId);
        exchange.setApplicantBookId(applicantBookId);
        exchange.setOwnerId(target.getOwnerId());
        exchange.setTargetBookId(targetBookId);
        exchange.setStatus(ExchangeStatus.PENDING);
        exchange.setApplicantConfirmed(0);
        exchange.setOwnerConfirmed(0);
        exchange.setRemark(remark == null ? null : remark.strip());
        exchange.setCreateUser(applicantId);
        exchange.setCreateAt(now);
        exchange.setUpdateUser(applicantId);
        exchange.setExpireAt(now.plusDays(EXPIRY_DAYS));
        exchanges.insert(exchange);
        updateBookStatus(applicantBookId, BookStatus.EXCHANGING, applicantId);
    }

    @Transactional
    public void accept(long userId, long exchangeId) {
        workflowLock.lock();
        BookExchange exchange = findRequired(exchangeId);
        requireOwner(exchange, userId);
        requireStatus(exchange, ExchangeStatus.PENDING);
        if (exchange.getExpireAt() != null && !exchange.getExpireAt().isAfter(LocalDateTime.now())) {
            throw new BizException("交换申请已超时");
        }
        Book target = requireBook(exchange.getTargetBookId());
        Book offered = requireBook(exchange.getApplicantBookId());
        if (target.getStatus() != BookStatus.AVAILABLE || offered.getStatus() != BookStatus.EXCHANGING) {
            throw new BizException("相关书籍当前不可进行这次交换");
        }
        requireEnabled(exchange.getOwnerId());
        requireEnabled(exchange.getApplicantId());

        exchange.setStatus(ExchangeStatus.HANDOVER);
        exchange.setApplicantConfirmed(0);
        exchange.setOwnerConfirmed(0);
        updateExchange(exchange, userId);
        updateBookStatus(target.getId(), BookStatus.EXCHANGING, userId);

        for (BookExchange competitor : exchanges.selectList(pendingForTarget(target.getId()))) {
            settle(competitor, ExchangeStatus.REJECTED, "发布人已与其他书友成交，系统自动拒绝", userId);
        }
    }

    @Transactional
    public void reject(long userId, long exchangeId) {
        workflowLock.lock();
        BookExchange exchange = findRequired(exchangeId);
        requireOwner(exchange, userId);
        requireStatus(exchange, ExchangeStatus.PENDING);
        settle(exchange, ExchangeStatus.REJECTED, "发布人拒绝了交换申请", userId);
    }

    @Transactional
    public void withdraw(long userId, long exchangeId) {
        workflowLock.lock();
        BookExchange exchange = findRequired(exchangeId);
        if (exchange.getApplicantId() != userId) {
            throw new BizException("只有申请人可以撤回此交换申请");
        }
        requireStatus(exchange, ExchangeStatus.PENDING);
        settle(exchange, ExchangeStatus.CANCELLED, "申请人撤回了交换申请", userId);
    }

    @Transactional
    public void confirm(long userId, long exchangeId) {
        workflowLock.lock();
        BookExchange exchange = findRequired(exchangeId);
        requireParticipant(exchange, userId);
        requireStatus(exchange, ExchangeStatus.HANDOVER);
        requireEnabled(userId);
        if (exchange.getApplicantId() == userId) {
            if (Integer.valueOf(1).equals(exchange.getApplicantConfirmed())) {
                throw new BizException("你已确认，正在等待对方确认");
            }
            exchange.setApplicantConfirmed(1);
        } else {
            if (Integer.valueOf(1).equals(exchange.getOwnerConfirmed())) {
                throw new BizException("你已确认，正在等待对方确认");
            }
            exchange.setOwnerConfirmed(1);
        }

        if (exchange.getApplicantConfirmed() == 1 && exchange.getOwnerConfirmed() == 1) {
            exchange.setStatus(ExchangeStatus.COMPLETED);
            exchange.setCompletedAt(LocalDateTime.now());
            updateBookStatus(exchange.getApplicantBookId(), BookStatus.TRADED, userId);
            updateBookStatus(exchange.getTargetBookId(), BookStatus.TRADED, userId);
            expireForTargetBook(exchange.getApplicantBookId(), userId, "目标书籍已交易");
        }
        updateExchange(exchange, userId);
    }

    @Transactional
    public void cancel(long userId, long exchangeId) {
        workflowLock.lock();
        BookExchange exchange = findRequired(exchangeId);
        requireParticipant(exchange, userId);
        requireStatus(exchange, ExchangeStatus.HANDOVER);
        requireEnabled(userId);
        settle(exchange, ExchangeStatus.CANCELLED, "交换参与者取消了交接", userId);
    }

    @Transactional
    public void expireForTargetBook(long bookId, long actorId, String reason) {
        workflowLock.lock();
        for (BookExchange exchange : exchanges.selectList(pendingForTarget(bookId))) {
            settle(exchange, ExchangeStatus.EXPIRED, reason, actorId);
        }
    }

    @Transactional
    public void expirePendingForUser(long userId, long actorId) {
        workflowLock.lock();
        List<BookExchange> pending = exchanges.selectList(Wrappers.lambdaQuery(BookExchange.class)
                .eq(BookExchange::getStatus, ExchangeStatus.PENDING)
                .and(query -> query.eq(BookExchange::getApplicantId, userId).or().eq(BookExchange::getOwnerId, userId)));
        for (BookExchange exchange : pending) {
            settle(exchange, ExchangeStatus.EXPIRED, "交换参与者的账号已停用", actorId);
        }
    }

    @Transactional
    public void cancelForReport(TargetType targetType, long targetId, long actorId) {
        workflowLock.lock();
        LambdaQueryWrapper<BookExchange> query = activeQuery();
        if (targetType == TargetType.BOOK) {
            query.and(related -> related.eq(BookExchange::getApplicantBookId, targetId)
                    .or().eq(BookExchange::getTargetBookId, targetId));
        } else {
            query.eq(BookExchange::getId, targetId);
        }
        List<BookExchange> active = exchanges.selectList(query);
        for (BookExchange exchange : active) {
            settle(exchange, ExchangeStatus.CANCELLED, "管理员处理违规举报后取消了交换", actorId);
        }
    }

    @Scheduled(initialDelay = 30_000, fixedDelay = 60_000)
    @Transactional
    public void expireOverdue() {
        workflowLock.lock();
        LocalDateTime now = LocalDateTime.now();
        List<BookExchange> overdue = exchanges.selectList(Wrappers.lambdaQuery(BookExchange.class)
                .eq(BookExchange::getStatus, ExchangeStatus.PENDING)
                .and(query -> query.le(BookExchange::getExpireAt, now)
                        .or(legacy -> legacy.isNull(BookExchange::getExpireAt)
                                .lt(BookExchange::getCreateAt, now.minusDays(EXPIRY_DAYS)))));
        for (BookExchange exchange : overdue) {
            settle(exchange, ExchangeStatus.EXPIRED, "交换申请超时未处理", null);
        }
    }

    private static LambdaQueryWrapper<BookExchange> activeQuery() {
        return Wrappers.lambdaQuery(BookExchange.class).in(BookExchange::getStatus, ACTIVE);
    }

    private static LambdaQueryWrapper<BookExchange> pendingForTarget(long bookId) {
        return Wrappers.lambdaQuery(BookExchange.class).eq(BookExchange::getStatus, ExchangeStatus.PENDING)
                .eq(BookExchange::getTargetBookId, bookId);
    }

    private Book requireBook(long id) {
        Book book = books.selectById(id);
        if (book == null) {
            throw new BizException("交换涉及的书籍不存在");
        }
        return book;
    }

    private void requireEnabled(long userId) {
        if (books.countEnabledOwner(userId) == 0) {
            throw new BizException("交换参与者的账号已停用");
        }
    }

    private static void requireOwner(BookExchange exchange, long userId) {
        if (exchange.getOwnerId() != userId) {
            throw new BizException("只有目标书籍的发布人可以处理此申请");
        }
    }

    private static void requireParticipant(BookExchange exchange, long userId) {
        if (exchange.getApplicantId() != userId && exchange.getOwnerId() != userId) {
            throw new BizException("你不是这笔交换的参与者");
        }
    }

    private static void requireStatus(BookExchange exchange, ExchangeStatus status) {
        if (exchange.getStatus() != status) {
            throw new BizException("交换状态已变更，请刷新后查看");
        }
    }

    private void settle(BookExchange exchange, ExchangeStatus resolvedStatus, String reason, Long actorId) {
        boolean handover = exchange.getStatus() == ExchangeStatus.HANDOVER;
        exchange.setStatus(resolvedStatus);
        exchange.setCancelReason(reason);
        updateExchange(exchange, actorId);
        releaseBook(exchange.getApplicantBookId(), actorId);
        if (handover) {
            releaseBook(exchange.getTargetBookId(), actorId);
        }
    }

    private void releaseBook(long bookId, Long actorId) {
        Book book = books.selectById(bookId);
        if (book != null && book.getStatus() == BookStatus.EXCHANGING) {
            BookStatus releasedStatus = books.countEnabledOwner(book.getOwnerId()) == 1
                    ? BookStatus.AVAILABLE : BookStatus.OFF_SHELF;
            updateBookStatus(bookId, releasedStatus, actorId);
        }
    }

    private void updateExchange(BookExchange exchange, Long actorId) {
        exchange.setUpdateUser(actorId);
        exchange.setUpdateTime(LocalDateTime.now());
        exchanges.update(exchange, Wrappers.lambdaUpdate(BookExchange.class)
                .eq(BookExchange::getId, exchange.getId())
                .set(actorId == null, BookExchange::getUpdateUser, null));
    }

    private void updateBookStatus(long id, BookStatus status, Long actorId) {
        books.update(null, Wrappers.lambdaUpdate(Book.class).eq(Book::getId, id)
                .set(Book::getStatus, status)
                .set(Book::getUpdateUser, actorId)
                .set(Book::getUpdateTime, LocalDateTime.now()));
    }
}
