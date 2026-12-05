package com.bookmgt.mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.bookmgt.common.enums.BookStatus;
import com.bookmgt.common.enums.RoleName;
import com.bookmgt.entity.Book;
import com.bookmgt.vo.BookView;
import org.apache.ibatis.annotations.Param;
import org.apache.ibatis.annotations.Select;

import java.util.List;

public interface BookMapper extends BaseMapper<Book> {
    Page<BookView> selectHall(Page<BookView> page, @Param("keyword") String keyword,
                              @Param("categoryId") Long categoryId, @Param("conditionLevel") Integer conditionLevel,
                              @Param("sort") String sort, @Param("viewerId") Long viewerId);

    Page<BookView> selectAdminBooks(Page<BookView> page, @Param("keyword") String keyword,
                                    @Param("status") BookStatus status);

    BookView selectDetail(@Param("bookId") long bookId);

    List<BookView> selectShelf(@Param("ownerId") long ownerId, @Param("status") BookStatus status);

    @Select("SELECT COUNT(*) FROM `user` WHERE id = #{userId} AND enabled = 1 AND deleted = 0")
    long countEnabledOwner(@Param("userId") long userId);

    @Select("SELECT id FROM `role` WHERE role_name = #{role} AND deleted = 0 FOR UPDATE")
    Long lockWorkflow(@Param("role") RoleName role);
}
