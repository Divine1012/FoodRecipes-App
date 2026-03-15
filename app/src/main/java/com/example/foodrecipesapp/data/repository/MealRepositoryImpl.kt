package com.example.foodrecipesapp.data.repository

import com.example.foodrecipesapp.data.local.CategoryDao
import com.example.foodrecipesapp.data.local.MealDao
import com.example.foodrecipesapp.data.local.SyncInfoDao
import com.example.foodrecipesapp.data.local.SyncInfoEntity
import com.example.foodrecipesapp.data.local.toCategory
import com.example.foodrecipesapp.data.local.toEntity
import com.example.foodrecipesapp.data.local.toMeal
import com.example.foodrecipesapp.data.remote.MealApi
import com.example.foodrecipesapp.data.remote.dto.toCategory
import com.example.foodrecipesapp.data.remote.dto.toMeal
import com.example.foodrecipesapp.domain.model.Category
import com.example.foodrecipesapp.domain.model.Meal
import com.example.foodrecipesapp.domain.repository.MealRepository

class MealRepositoryImpl(
    private val api: MealApi,
    private val mealDao: MealDao,
    private val categoryDao: CategoryDao,
    private val syncInfoDao: SyncInfoDao
) : MealRepository {

    companion object {
        private const val CATEGORIES_SYNC_KEY = "categories"
    }

    override suspend fun searchMeals(query: String): List<Meal> {
        return try {
            val remoteMeals = refreshSearchMeals(query)
            remoteMeals
        } catch (_: Exception) {
            mealDao.searchMeals(query).map { it.toMeal() }
        }
    }

    override suspend fun getMealDetail(id: String): Meal? {
        return try {
            val remoteMeal = api.getMealDetail(id).meals?.firstOrNull()?.toMeal()
            if (remoteMeal != null) {
                mealDao.insertMeal(remoteMeal.toEntity())
            }
            remoteMeal ?: mealDao.getMealById(id)?.toMeal()
        } catch (_: Exception) {
            mealDao.getMealById(id)?.toMeal()
        }
    }

    override suspend fun getCategories(): List<Category> {
        return try {
            val remoteCategories = refreshCategoriesAndReturn()
            remoteCategories
        } catch (_: Exception) {
            categoryDao.getAllCategories().map { it.toCategory() }
        }
    }

    override suspend fun getMealsByCategory(category: String): List<Meal> {
        return try {
            val remoteMeals = refreshMealsByCategory(category)
            remoteMeals
        } catch (_: Exception) {
            mealDao.getMealsByCategory(category).map { it.toMeal() }
        }
    }

    override suspend fun refreshCategories() {
        refreshCategoriesAndReturn()
    }

    suspend fun getCachedMeals(query: String): List<Meal> {
        return mealDao.searchMeals(query).map { it.toMeal() }
    }

    suspend fun getCachedMealsByCategory(category: String): List<Meal> {
        return mealDao.getMealsByCategory(category).map { it.toMeal() }
    }

    suspend fun getCachedCategories(): List<Category> {
        return categoryDao.getAllCategories().map { it.toCategory() }
    }

    suspend fun refreshSearchMeals(query: String): List<Meal> {
        val remoteMeals = api.searchMeals(query).meals?.map { it.toMeal() } ?: emptyList()
        val mergedMeals = mergeWithCachedMeals(remoteMeals)
        mealDao.insertMeals(mergedMeals.map { it.toEntity() })
        markSynced(searchSyncKey(query))
        return mergedMeals
    }

    suspend fun refreshMealsByCategory(category: String): List<Meal> {
        val remoteMeals = api.getMealsByCategory(category).meals?.map { it.toMeal() } ?: emptyList()
        val mergedMeals = mergeWithCachedMeals(remoteMeals)
        mealDao.insertMeals(mergedMeals.map { it.toEntity() })
        markSynced(categorySyncKey(category))
        return mergedMeals
    }

    suspend fun shouldRefreshSearch(query: String, maxAgeMillis: Long): Boolean {
        return shouldRefresh(searchSyncKey(query), maxAgeMillis)
    }

    suspend fun shouldRefreshCategory(category: String, maxAgeMillis: Long): Boolean {
        return shouldRefresh(categorySyncKey(category), maxAgeMillis)
    }

    suspend fun shouldRefreshCategories(maxAgeMillis: Long): Boolean {
        return shouldRefresh(CATEGORIES_SYNC_KEY, maxAgeMillis)
    }

    private suspend fun refreshCategoriesAndReturn(): List<Category> {
        val remoteCategories = api.getCategories().categories.map { it.toCategory() }
        categoryDao.clearCategories()
        categoryDao.insertCategories(remoteCategories.map { it.toEntity() })
        markSynced(CATEGORIES_SYNC_KEY)
        return remoteCategories
    }

    private suspend fun mergeWithCachedMeals(remoteMeals: List<Meal>): List<Meal> {
        if (remoteMeals.isEmpty()) {
            return emptyList()
        }

        val cachedMealsById = mealDao.getMealsByIds(remoteMeals.map { it.id })
            .associateBy { it.id }

        return remoteMeals.map { remoteMeal ->
            val cachedMeal = cachedMealsById[remoteMeal.id]?.toMeal()
            remoteMeal.copy(
                category = remoteMeal.category.ifBlank { cachedMeal?.category.orEmpty() },
                area = remoteMeal.area.ifBlank { cachedMeal?.area.orEmpty() },
                instructions = remoteMeal.instructions.ifBlank { cachedMeal?.instructions.orEmpty() },
                ingredients = if (remoteMeal.ingredients.isEmpty()) {
                    cachedMeal?.ingredients.orEmpty()
                } else {
                    remoteMeal.ingredients
                }
            )
        }
    }

    private suspend fun shouldRefresh(key: String, maxAgeMillis: Long): Boolean {
        val syncInfo = syncInfoDao.getSyncInfo(key) ?: return true
        return System.currentTimeMillis() - syncInfo.lastSyncTime > maxAgeMillis
    }

    private suspend fun markSynced(key: String) {
        syncInfoDao.insertSyncInfo(
            SyncInfoEntity(
                key = key,
                lastSyncTime = System.currentTimeMillis()
            )
        )
    }

    private fun searchSyncKey(query: String): String = "search:${query.trim().lowercase()}"

    private fun categorySyncKey(category: String): String = "category:${category.trim().lowercase()}"
}
