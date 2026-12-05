package com.bookmgt.service;

import com.bookmgt.common.PageResult;
import com.bookmgt.common.enums.BookStatus;
import com.bookmgt.dto.BookForm;
import com.bookmgt.entity.Book;
import com.bookmgt.vo.BookView;
import java.util.List;
import org.springframework.web.multipart.MultipartFile;

/**
 * 书籍相关业务：广场查询、书架维护、上下架与管理员强制下架。
 */
public interface BookService {

    PageResult<BookView> hall(String keyword, Long categoryId, Integer conditionLevel,
                              String sort, long page, Long viewerId);

    BookView detail(long id);

    List<BookView> shelf(long ownerId, BookStatus status);

    List<BookView> available(long ownerId);

    PageResult<BookView> adminList(String keyword, BookStatus status, long page);

    long count();

    long countByCategory(long categoryId);

    Book findRequired(long id);

    Book requireOwned(long ownerId, long id);

    Book requireEditable(long ownerId, long id);

    void publish(long ownerId, BookForm form, MultipartFile cover);

    void edit(long ownerId, long id, BookForm form, MultipartFile cover);

    void setOnShelf(long ownerId, long id, boolean onShelf);

    void delete(long ownerId, long id);

    void adminOffShelf(long bookId, long adminId);

    void offShelfAvailableByOwner(long ownerId, long actorId);
}
