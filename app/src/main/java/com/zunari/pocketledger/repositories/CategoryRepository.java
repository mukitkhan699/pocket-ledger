package com.zunari.pocketledger.repositories;

import android.content.Context;

import com.zunari.pocketledger.database.CategoryDao;
import com.zunari.pocketledger.models.Category;
import com.zunari.pocketledger.utils.DateUtils;
import com.zunari.pocketledger.utils.Ids;

import java.util.List;

public class CategoryRepository {

    private final CategoryDao categoryDao;

    public CategoryRepository(Context context) {
        this.categoryDao = new CategoryDao(context);
    }

    public List<Category> list(String userId, String type) {
        return categoryDao.list(userId, type);
    }

    public Category find(String userId, String id) {
        return categoryDao.findById(userId, id);
    }

    public Category findByName(String userId, String name) {
        return categoryDao.findByName(userId, name);
    }

    public Category create(String userId, String name, String type, String icon, String color, boolean isFood) {
        Category category = new Category();
        category.id = Ids.newId();
        category.userId = userId;
        category.name = name;
        category.type = type;
        category.icon = icon;
        category.color = color;
        category.isDefault = false;
        category.isFood = isFood;
        category.createdAt = DateUtils.nowIso();
        category.updatedAt = category.createdAt;
        categoryDao.upsert(category);
        return category;
    }

    public void update(Category category) {
        category.updatedAt = DateUtils.nowIso();
        categoryDao.upsert(category);
    }

    public void delete(String userId, String id) {
        categoryDao.softDelete(userId, id, DateUtils.nowIso());
    }

    public boolean nameExists(String userId, String name, String excludeId) {
        return categoryDao.nameExists(userId, name, excludeId);
    }
}
