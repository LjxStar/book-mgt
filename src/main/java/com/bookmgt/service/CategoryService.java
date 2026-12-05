package com.bookmgt.service;

import com.bookmgt.entity.Category;
import java.util.List;

/**
 * 分类业务：列表读取与后台维护，列表走 Redis 缓存。
 */
public interface CategoryService {

    List<Category> list();

    void save(Long id, String name, Integer sort, String description, long actorId);

    void delete(long id, long actorId);
}
