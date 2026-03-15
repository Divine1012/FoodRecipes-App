package com.example.foodrecipesapp.ui.list

import android.app.Application
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.example.foodrecipesapp.FoodApplication
import com.example.foodrecipesapp.data.remote.RetrofitInstance
import com.example.foodrecipesapp.data.repository.MealRepositoryImpl
import com.example.foodrecipesapp.domain.model.Meal
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import kotlinx.coroutines.supervisorScope

class MealListViewModel(application: Application) : AndroidViewModel(application) {

    companion object {
        private const val DEFAULT_QUERY = "chicken"
        private const val SYNC_MAX_AGE_MILLIS = 30L * 60L * 1000L
    }

    private val database = (application as FoodApplication).database

    private val repository = MealRepositoryImpl(
        api = RetrofitInstance.api,
        mealDao = database.mealDao(),
        categoryDao = database.categoryDao(),
        syncInfoDao = database.syncInfoDao()
    )

    private val _uiState = MutableStateFlow(MealListUiState())
    val uiState: StateFlow<MealListUiState> = _uiState.asStateFlow()
    private var hasPreloadedFromSplash = false

    init {
        refreshIfStale()
    }

    fun onSearchQueryChange(query: String) {
        _uiState.value = _uiState.value.copy(
            searchQuery = query,
            selectedCategory = null
        )
    }

    fun onCategorySelected(category: String) {
        _uiState.value = _uiState.value.copy(
            selectedCategory = category
        )
        loadMealsByCategory(category)
    }

    fun clearCategorySelection() {
        _uiState.value = _uiState.value.copy(selectedCategory = null)
        loadMeals()
    }

    fun loadCategories(forceRefresh: Boolean = false) {
        viewModelScope.launch {
            loadCategoriesInternal(forceRefresh = forceRefresh)
        }
    }

    fun loadMeals(forceRefresh: Boolean = false) {
        viewModelScope.launch {
            loadMealsInternal(forceRefresh = forceRefresh, resetSelectedCategory = true)
        }
    }

    fun loadMealsByCategory(category: String) {
        viewModelScope.launch {
            loadMealsByCategoryInternal(category = category)
        }
    }

    fun loadNextPage() {
        val state = _uiState.value
        if (state.isLoading || !state.canLoadMore) {
            return
        }

        val nextPage = state.currentPage + 1
        val nextVisibleMeals = state.meals.take(nextPage * state.pageSize)

        _uiState.value = state.copy(
            visibleMeals = nextVisibleMeals,
            currentPage = nextPage,
            canLoadMore = nextVisibleMeals.size < state.meals.size
        )
    }

    fun retryCurrentRequest() {
        val selectedCategory = _uiState.value.selectedCategory
        if (selectedCategory == null) {
            loadMeals(forceRefresh = true)
        } else {
            viewModelScope.launch {
                loadMealsByCategoryInternal(category = selectedCategory, forceRefresh = true)
            }
        }
    }

    fun refreshIfStale() {
        viewModelScope.launch {
            loadCategoriesInternal(forceRefresh = false)
            val selectedCategory = _uiState.value.selectedCategory
            if (selectedCategory == null) {
                loadMealsInternal(forceRefresh = false, resetSelectedCategory = false)
            } else {
                loadMealsByCategoryInternal(category = selectedCategory, forceRefresh = false)
            }
        }
    }

    suspend fun preloadFromSplash() {
        if (hasPreloadedFromSplash) {
            return
        }

        hasPreloadedFromSplash = true
        supervisorScope {
            loadCategoriesInternal(forceRefresh = false)
            loadMealsInternal(forceRefresh = false, resetSelectedCategory = false)
        }
    }

    private suspend fun loadCategoriesInternal(forceRefresh: Boolean) {
        val cachedCategories = repository.getCachedCategories()
        if (cachedCategories.isNotEmpty()) {
            _uiState.value = _uiState.value.copy(categories = cachedCategories)
        }

        val shouldRefresh = forceRefresh ||
            cachedCategories.isEmpty() ||
            repository.shouldRefreshCategories(SYNC_MAX_AGE_MILLIS)

        if (!shouldRefresh) {
            return
        }

        try {
            val categories = repository.getCategories()
            _uiState.value = _uiState.value.copy(categories = categories)
        } catch (_: Exception) {
        }
    }

    private suspend fun loadMealsInternal(
        forceRefresh: Boolean,
        resetSelectedCategory: Boolean
    ) {
        val query = _uiState.value.searchQuery.ifBlank { DEFAULT_QUERY }
        val cachedMeals = repository.getCachedMeals(query)

        _uiState.value = _uiState.value.copy(
            isLoading = cachedMeals.isEmpty(),
            error = null,
            selectedCategory = if (resetSelectedCategory) null else _uiState.value.selectedCategory
        )

        if (cachedMeals.isNotEmpty()) {
            setMeals(cachedMeals)
        }

        val shouldRefresh = forceRefresh ||
            cachedMeals.isEmpty() ||
            repository.shouldRefreshSearch(query, SYNC_MAX_AGE_MILLIS)

        if (!shouldRefresh) {
            _uiState.value = _uiState.value.copy(isLoading = false)
            return
        }

        try {
            val meals = repository.refreshSearchMeals(query)
            setMeals(meals)
        } catch (e: Exception) {
            if (cachedMeals.isNotEmpty()) {
                setMeals(
                    meals = cachedMeals,
                    infoMessage = "Connexion indisponible, affichage des recettes en cache.",
                    isShowingCachedData = true
                )
            } else {
                _uiState.value = _uiState.value.copy(
                    isLoading = false,
                    meals = emptyList(),
                    visibleMeals = emptyList(),
                    error = e.message ?: "Une erreur est survenue"
                )
            }
        }
    }

    private suspend fun loadMealsByCategoryInternal(
        category: String,
        forceRefresh: Boolean = false
    ) {
        val cachedMeals = repository.getCachedMealsByCategory(category)

        _uiState.value = _uiState.value.copy(
            isLoading = cachedMeals.isEmpty(),
            error = null,
            selectedCategory = category
        )

        if (cachedMeals.isNotEmpty()) {
            setMeals(cachedMeals)
        }

        val shouldRefresh = forceRefresh ||
            cachedMeals.isEmpty() ||
            repository.shouldRefreshCategory(category, SYNC_MAX_AGE_MILLIS)

        if (!shouldRefresh) {
            _uiState.value = _uiState.value.copy(isLoading = false)
            return
        }

        try {
            val meals = repository.refreshMealsByCategory(category)
            setMeals(meals)
        } catch (e: Exception) {
            if (cachedMeals.isNotEmpty()) {
                setMeals(
                    meals = cachedMeals,
                    infoMessage = "Mode hors ligne : categorie chargee depuis le cache local.",
                    isShowingCachedData = true
                )
            } else {
                _uiState.value = _uiState.value.copy(
                    isLoading = false,
                    meals = emptyList(),
                    visibleMeals = emptyList(),
                    error = e.message ?: "Une erreur est survenue"
                )
            }
        }
    }

    private fun setMeals(
        meals: List<Meal>,
        infoMessage: String? = null,
        isShowingCachedData: Boolean = false
    ) {
        val pageSize = _uiState.value.pageSize
        val visibleMeals = meals.take(pageSize)

        _uiState.value = _uiState.value.copy(
            isLoading = false,
            meals = meals,
            visibleMeals = visibleMeals,
            error = null,
            infoMessage = infoMessage,
            isShowingCachedData = isShowingCachedData,
            currentPage = 1,
            canLoadMore = visibleMeals.size < meals.size
        )
    }
}
