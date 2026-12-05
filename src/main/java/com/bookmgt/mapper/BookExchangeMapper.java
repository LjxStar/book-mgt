package com.bookmgt.mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.bookmgt.entity.BookExchange;
import com.bookmgt.vo.ExchangeView;
import org.apache.ibatis.annotations.Param;

public interface BookExchangeMapper extends BaseMapper<BookExchange> {
    Page<ExchangeView> selectExchangePage(Page<ExchangeView> page, @Param("userId") long userId,
                                          @Param("received") boolean received);

    long countActions(@Param("userId") long userId);
}
