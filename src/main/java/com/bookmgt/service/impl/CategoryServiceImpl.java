package com.bookmgt.service.impl;

import com.baomidou.mybatisplus.core.toolkit.Wrappers;
import com.bookmgt.common.BizException;
import com.bookmgt.entity.Book;
import com.bookmgt.entity.Category;
import com.bookmgt.mapper.BookMapper;
import com.bookmgt.mapper.CategoryMapper;
import java.util.List;

import com.bookmgt.service.BookWorkflowLock;
import com.bookmgt.service.CategoryService;
import lombok.RequiredArgsConstructor;
import org.springframework.cache.annotation.CacheEvict;
import org.springframework.cache.annotation.Cacheable;
import org.springframework.dao.DuplicateKeyException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
@RequiredArgsConstructor
public class CategoryServiceImpl implements CategoryService {
    private final CategoryMapper categories;
    private final BookMapper books;
    private final BookWorkflowLock workflow;

    @Cacheable("category")
    public List<Category> list() {
        return categories.selectList(Wrappers.<Category>lambdaQuery()
            .orderByAsc(Category::getSort, Category::getId));
    }

    @Transactional
    @CacheEvict(cacheNames = "category", allEntries = true)
    public void save(Long id, String name, Integer sort, String description, long actorId) {
        workflow.lock();
        name = name == null ? "" : name.strip();
        description = description == null ? "" : description.strip();
        if (name.isEmpty() || name.length() > 50) {
            throw new BizException("分类名称须为 1–50 个字符");
        }
        if (description.length() > 200) {
            throw new BizException("分类描述不能超过 200 个字符");
        }
        if (categories.exists(Wrappers.<Category>lambdaQuery().eq(Category::getName, name)
                .ne(id != null, Category::getId, id))) {
            throw new BizException("分类名称已存在");
        }
        Category category = id == null ? new Category() : find(id);
        category.setName(name);
        category.setSort(sort == null ? 0 : sort);
        category.setDescription(description);
        category.setUpdateUser(actorId);
        try {
            if (id == null) {
                category.setCreateUser(actorId);
                categories.insert(category);
            } else {
                categories.updateById(category);
            }
        } catch (DuplicateKeyException exception) {
            throw new BizException("分类名称已存在");
        }
    }

    @Transactional
    @CacheEvict(cacheNames = "category", allEntries = true)
    public void delete(long id, long actorId) {
        workflow.lock();
        find(id);
        long count = books.selectCount(Wrappers.<Book>lambdaQuery().eq(Book::getCategoryId, id));
        if (count > 0) {
            throw new BizException("该分类下还有 " + count + " 本书，无法删除");
        }
        categories.update(null, Wrappers.<Category>lambdaUpdate()
            .eq(Category::getId, id).set(Category::getUpdateUser, actorId));
        categories.deleteById(id);
    }

    private Category find(long id) {
        Category category = categories.selectById(id);
        if (category == null) {
            throw new BizException("分类不存在");
        }
        return category;
    }
}
