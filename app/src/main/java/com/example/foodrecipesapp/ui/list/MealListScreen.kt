package com.example.foodrecipesapp.ui.list

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.AssistChip
import androidx.compose.material3.AssistChipDefaults
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.snapshotFlow
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import androidx.lifecycle.viewmodel.compose.viewModel
import com.example.foodrecipesapp.ui.components.CategoryChips
import com.example.foodrecipesapp.ui.components.ErrorContent
import com.example.foodrecipesapp.ui.components.FoodTopBar
import com.example.foodrecipesapp.ui.components.MealCard
import com.example.foodrecipesapp.ui.components.SearchBar
import com.example.foodrecipesapp.ui.theme.FoodOrange
import com.example.foodrecipesapp.ui.theme.FoodScreenBackground

@Composable
fun MealListScreen(
    onMealClick: (String) -> Unit,
    viewModel: MealListViewModel = viewModel()
) {
    val uiState by viewModel.uiState.collectAsState()
    val listState = rememberLazyListState()

    LaunchedEffect(Unit) {
        viewModel.refreshIfStale()
    }

    LaunchedEffect(listState, uiState.visibleMeals.size, uiState.canLoadMore) {
        snapshotFlow {
            val lastVisibleItemIndex = listState.layoutInfo.visibleItemsInfo.lastOrNull()?.index ?: 0
            val totalItemsCount = listState.layoutInfo.totalItemsCount
            lastVisibleItemIndex to totalItemsCount
        }.collect { (lastVisibleItemIndex, totalItemsCount) ->
            if (!uiState.canLoadMore || totalItemsCount == 0) {
                return@collect
            }

            if (lastVisibleItemIndex >= totalItemsCount - 3) {
                viewModel.loadNextPage()
            }
        }
    }

    when {
        uiState.isLoading && uiState.visibleMeals.isEmpty() -> {
            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .background(FoodScreenBackground)
            ) {
                FoodTopBar()

                Column(
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(24.dp),
                    verticalArrangement = Arrangement.Center
                ) {
                    CircularProgressIndicator()
                    Text(
                        text = "Chargement des recettes...",
                        modifier = Modifier.padding(top = 16.dp)
                    )
                }
            }
        }

        uiState.error != null -> {
            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .background(FoodScreenBackground)
            ) {
                FoodTopBar()

                ErrorContent(
                    message = uiState.error ?: "Erreur inconnue",
                    onRetry = { viewModel.retryCurrentRequest() }
                )
            }
        }

        else -> {
            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .background(FoodScreenBackground)
            ) {
                FoodTopBar()

                LazyColumn(
                    modifier = Modifier.fillMaxSize(),
                    state = listState,
                    contentPadding = PaddingValues(10.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    item {
                        SearchBar(
                            value = uiState.searchQuery,
                            onValueChange = { newValue ->
                                viewModel.onSearchQueryChange(newValue)
                            }
                        )
                    }

                    item {
                        Button(
                            onClick = { viewModel.loadMeals() },
                            colors = ButtonDefaults.buttonColors(
                                containerColor = FoodOrange
                            )
                        ) {
                            Text("Rechercher")
                        }
                    }

                    uiState.infoMessage?.let { message ->
                        item {
                            AssistChip(
                                onClick = { },
                                label = { Text(message) },
                                colors = AssistChipDefaults.assistChipColors(
                                    containerColor = if (uiState.isShowingCachedData) {
                                        FoodOrange.copy(alpha = 0.18f)
                                    } else {
                                        FoodOrange.copy(alpha = 0.12f)
                                    }
                                )
                            )
                        }
                    }

                    if (uiState.meals.isNotEmpty()) {
                        item {
                            val progress = uiState.visibleMeals.size.toFloat() / uiState.meals.size.toFloat()

                            Column(
                                verticalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                Text(
                                    text = "${uiState.visibleMeals.size} recettes affichees sur ${uiState.meals.size}"
                                )

                                LinearProgressIndicator(
                                    progress = { progress },
                                    modifier = Modifier.fillMaxWidth()
                                )

                                if (uiState.canLoadMore) {
                                    Text(
                                        text = "Descends en bas de la liste pour charger la page suivante."
                                    )
                                }
                            }
                        }
                    }

                    if (uiState.categories.isNotEmpty()) {
                        item {
                            CategoryChips(
                                categories = uiState.categories,
                                selectedCategory = uiState.selectedCategory,
                                onCategoryClick = { category ->
                                    viewModel.onCategorySelected(category)
                                },
                                onClearSelection = {
                                    viewModel.clearCategorySelection()
                                }
                            )
                        }
                    }

                    items(
                        items = uiState.visibleMeals,
                        key = { meal -> meal.id }
                    ) { meal ->
                        MealCard(
                            meal = meal,
                            onClick = { onMealClick(meal.id) }
                        )
                    }

                    if (uiState.canLoadMore) {
                        item {
                            Column(
                                modifier = Modifier.padding(16.dp),
                                verticalArrangement = Arrangement.spacedBy(12.dp)
                            ) {
                                Button(
                                    onClick = { viewModel.loadNextPage() },
                                    colors = ButtonDefaults.buttonColors(
                                        containerColor = FoodOrange
                                    )
                                ) {
                                    Text("Charger plus")
                                }

                                CircularProgressIndicator()
                            }
                        }
                    }
                }
            }
        }
    }
}
