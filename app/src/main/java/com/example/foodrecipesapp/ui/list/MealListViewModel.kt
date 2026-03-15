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

class MealListViewModel(application: Application) : AndroidViewModel(application) {

    private val database = (application as FoodApplication).database

    private val repository = MealRepositoryImpl(
        api = RetrofitInstance.api,
        mealDao = database.mealDao(),
        categoryDao = database.categoryDao()
    )

    private val _uiState = MutableStateFlow(MealListUiState())
    val uiState: StateFlow<MealListUiState> = _uiState.asStateFlow()

    init {
        loadCategories()
        loadMeals()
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

    fun loadCategories() {
        viewModelScope.launch {
            try {
                val categories = repository.getCategories()
                _uiState.value = _uiState.value.copy(categories = categories)
            } catch (_: Exception) {
            }
        }
    }

    fun loadMeals() {
        viewModelScope.launch {
            _uiState.value = _uiState.value.copy(
                isLoading = true,
                error = null,
                selectedCategory = null
            )

            try {
                val query = _uiState.value.searchQuery.ifBlank { "chicken" }
                val meals = repository.searchMeals(query)
                setMeals(meals)
            } catch (e: Exception) {
                _uiState.value = _uiState.value.copy(
                    isLoading = false,
                    meals = emptyList(),
                    visibleMeals = emptyList(),
                    error = e.message ?: "Une erreur est survenue"
                )
            }
        }
    }

    fun loadMealsByCategory(category: String) {
        viewModelScope.launch {
            _uiState.value = _uiState.value.copy(
                isLoading = true,
                error = null
            )

            try {
                val meals = repository.getMealsByCategory(category)
                setMeals(meals)
            } catch (e: Exception) {
                _uiState.value = _uiState.value.copy(
                    isLoading = false,
                    meals = emptyList(),
                    visibleMeals = emptyList(),
                    error = e.message ?: "Une erreur est survenue"
                )
            }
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

    private fun setMeals(meals: List<Meal>) {
        val pageSize = _uiState.value.pageSize
        val visibleMeals = meals.take(pageSize)

        _uiState.value = _uiState.value.copy(
            isLoading = false,
            meals = meals,
            visibleMeals = visibleMeals,
            error = null,
            currentPage = 1,
            canLoadMore = visibleMeals.size < meals.size
        )
    }
}
