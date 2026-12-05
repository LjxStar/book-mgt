package com.bookmgt.service.impl;

import com.baomidou.mybatisplus.core.toolkit.Wrappers;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.bookmgt.common.BizException;
import com.bookmgt.common.PageResult;
import com.bookmgt.common.enums.BookStatus;
import com.bookmgt.dto.BookForm;
import com.bookmgt.entity.Book;
import com.bookmgt.mapper.BookMapper;
import com.bookmgt.mapper.CategoryMapper;
import com.bookmgt.service.BookService;
import com.bookmgt.service.BookWorkflowLock;
import com.bookmgt.service.ExchangeService;
import com.bookmgt.service.FileStorageService;
import com.bookmgt.vo.BookView;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.multipart.MultipartFile;
import org.springframework.web.server.ResponseStatusException;

import java.time.LocalDateTime;
import java.util.List;

@Service
@RequiredArgsConstructor
public class BookServiceImpl implements BookService {
    private static final int HALL_PAGE_SIZE = 16;
    private static final int ADMIN_PAGE_SIZE = 15;

    private final BookMapper books;
    private final CategoryMapper categories;
    private final ExchangeService exchanges;
    private final BookWorkflowLock workflowLock;
    private final FileStorageService files;

    public PageResult<BookView> hall(String keyword, Long categoryId, Integer conditionLevel,
                                    String sort, long page, Long viewerId) {
        Page<BookView> result = books.selectHall(Page.of(Math.max(page, 1), HALL_PAGE_SIZE),
                trim(keyword), categoryId, conditionLevel, sort, viewerId);
        return new PageResult<>(result.getRecords(), result.getTotal(), result.getCurrent(), result.getSize());
    }

    public BookView detail(long id) {
        BookView book = books.selectDetail(id);
        if (book == null) {
            throw new ResponseStatusException(HttpStatus.NOT_FOUND, "书籍不存在");
        }
        return book;
    }

    public List<BookView> shelf(long ownerId, BookStatus status) {
        return books.selectShelf(ownerId, status);
    }

    public List<BookView> available(long ownerId) {
        return shelf(ownerId, BookStatus.AVAILABLE);
    }

    public PageResult<BookView> adminList(String keyword, BookStatus status, long page) {
        Page<BookView> result = books.selectAdminBooks(Page.of(Math.max(page, 1), ADMIN_PAGE_SIZE), trim(keyword), status);
        return new PageResult<>(result.getRecords(), result.getTotal(), result.getCurrent(), result.getSize());
    }

    public long count() {
        return books.selectCount(null);
    }

    public long countByCategory(long categoryId) {
        return books.selectCount(Wrappers.lambdaQuery(Book.class).eq(Book::getCategoryId, categoryId));
    }

    public Book findRequired(long id) {
        Book book = books.selectById(id);
        if (book == null) {
            throw new BizException("书籍不存在");
        }
        return book;
    }

    public Book requireOwned(long ownerId, long id) {
        Book book = findRequired(id);
        if (book.getOwnerId() != ownerId) {
            throw new BizException("只能操作自己发布的书籍");
        }
        return book;
    }

    public Book requireEditable(long ownerId, long id) {
        Book book = requireOwned(ownerId, id);
        if (book.getStatus() != BookStatus.AVAILABLE && book.getStatus() != BookStatus.OFF_SHELF) {
            throw new BizException("交换中或已交易的书籍不能编辑");
        }
        return book;
    }

    @Transactional
    public void publish(long ownerId, BookForm form, MultipartFile cover) {
        workflowLock.lock();
        requireEnabled(ownerId);
        if (cover == null || cover.isEmpty()) {
            throw new BizException("请上传书籍封面");
        }

        Book book = new Book();
        applyForm(book, form);
        book.setCoverUrl(files.upload(cover, "covers"));
        book.setOwnerId(ownerId);
        book.setStatus(BookStatus.AVAILABLE);
        book.setCreateUser(ownerId);
        book.setUpdateUser(ownerId);
        books.insert(book);
    }

    @Transactional
    public void edit(long ownerId, long id, BookForm form, MultipartFile cover) {
        workflowLock.lock();
        requireEnabled(ownerId);
        Book book = requireEditable(ownerId, id);
        applyForm(book, form);
        if (cover != null && !cover.isEmpty()) {
            String previousCover = book.getCoverUrl();
            book.setCoverUrl(files.upload(cover, "covers"));
            files.deleteAfterCommit(previousCover);
        }
        book.setUpdateUser(ownerId);
        book.setUpdateTime(LocalDateTime.now());
        books.updateById(book);
    }

    @Transactional
    public void setOnShelf(long ownerId, long id, boolean onShelf) {
        workflowLock.lock();
        requireEnabled(ownerId);
        Book book = requireOwned(ownerId, id);
        if (!onShelf) {
            offShelf(book, ownerId, "目标书籍已下架");
            return;
        }
        if (book.getStatus() != BookStatus.OFF_SHELF) {
            throw new BizException("只有已下架的书籍可以重新上架");
        }
        updateStatus(id, BookStatus.AVAILABLE, ownerId);
    }

    @Transactional
    public void delete(long ownerId, long id) {
        workflowLock.lock();
        requireEnabled(ownerId);
        Book book = requireOwned(ownerId, id);
        if (exchanges.countActiveForBook(id) > 0) {
            throw new BizException("请先处理进行中的交换");
        }
        books.update(null, Wrappers.lambdaUpdate(Book.class).eq(Book::getId, id)
                .set(Book::getDeleted, 1)
                .set(Book::getUpdateUser, ownerId)
                .set(Book::getUpdateTime, LocalDateTime.now()));
        files.deleteAfterCommit(book.getCoverUrl());
    }

    @Transactional
    public void adminOffShelf(long bookId, long adminId) {
        workflowLock.lock();
        offShelf(findRequired(bookId), adminId, "目标书籍已被管理员下架");
    }

    @Transactional
    public void offShelfAvailableByOwner(long ownerId, long actorId) {
        workflowLock.lock();
        books.update(null, Wrappers.lambdaUpdate(Book.class)
                .eq(Book::getOwnerId, ownerId)
                .eq(Book::getStatus, BookStatus.AVAILABLE)
                .set(Book::getStatus, BookStatus.OFF_SHELF)
                .set(Book::getUpdateUser, actorId)
                .set(Book::getUpdateTime, LocalDateTime.now()));
    }

    private void applyForm(Book book, BookForm form) {
        String title = trim(form.getTitle());
        String author = trim(form.getAuthor());
        String description = trim(form.getDescription());
        if (title.isEmpty() || title.length() > 100 || author.length() > 100 || description.length() > 1000) {
            throw new BizException("请检查书名、作者或简介的长度");
        }
        if (form.getCategoryId() == null || categories.selectById(form.getCategoryId()) == null) {
            throw new BizException("请选择有效的分类");
        }
        Integer conditionLevel = form.getConditionLevel();
        if (conditionLevel == null || conditionLevel < 1 || conditionLevel > 5) {
            throw new BizException("请选择正确的成色");
        }
        book.setTitle(title);
        book.setAuthor(author);
        book.setDescription(description);
        book.setCategoryId(form.getCategoryId());
        book.setConditionLevel(conditionLevel);
    }

    private void offShelf(Book book, long actorId, String reason) {
        if (book.getStatus() == BookStatus.EXCHANGING) {
            throw new BizException("书籍正在交换，请先处理进行中的交换");
        }
        if (book.getStatus() != BookStatus.AVAILABLE) {
            throw new BizException("只有可交换的书籍可以下架");
        }
        updateStatus(book.getId(), BookStatus.OFF_SHELF, actorId);
        exchanges.expireForTargetBook(book.getId(), actorId, reason);
    }

    private void updateStatus(long id, BookStatus status, long actorId) {
        books.update(null, Wrappers.lambdaUpdate(Book.class).eq(Book::getId, id)
                .set(Book::getStatus, status)
                .set(Book::getUpdateUser, actorId)
                .set(Book::getUpdateTime, LocalDateTime.now()));
    }

    private void requireEnabled(long ownerId) {
        if (books.countEnabledOwner(ownerId) == 0) {
            throw new BizException("账号已停用，无法修改书籍");
        }
    }

    private static String trim(String value) {
        return value == null ? "" : value.strip();
    }
}
