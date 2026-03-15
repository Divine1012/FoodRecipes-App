package com.example.foodrecipesapp.ui.detail

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.unit.dp
import androidx.lifecycle.viewmodel.compose.viewModel
import coil.compose.AsyncImage
import com.example.foodrecipesapp.ui.components.ErrorContent
import com.example.foodrecipesapp.ui.components.FoodTopBar

@Composable
fun MealDetailScreen(
    mealId: String,
    onBack: () -> Unit,
    viewModel: MealDetailViewModel = viewModel()
) {
    val uiState by viewModel.uiState.collectAsState()

    BackHandler(onBack = onBack)

    LaunchedEffect(mealId) {
        viewModel.loadMealDetail(mealId)
    }

    when {
        uiState.isLoading -> {
            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .background(Color(0xFFEDEDED))
            ) {
                FoodTopBar(showTitle = false, onBackClick = onBack)

                Column(
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(24.dp),
                    verticalArrangement = Arrangement.Center
                ) {
                    CircularProgressIndicator()
                    Text(
                        text = "Chargement du detail...",
                        modifier = Modifier.padding(top = 16.dp)
                    )
                }
            }
        }

        uiState.error != null -> {
            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .background(Color(0xFFEDEDED))
            ) {
                FoodTopBar(showTitle = false, onBackClick = onBack)

                ErrorContent(
                    message = uiState.error ?: "Erreur inconnue",
                    onRetry = { viewModel.loadMealDetail(mealId) }
                )
            }
        }

        uiState.meal != null -> {
            val meal = uiState.meal!!

            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .background(Color(0xFFEDEDED))
            ) {
                FoodTopBar(showTitle = false, onBackClick = onBack)

                Column(
                    modifier = Modifier
                        .fillMaxSize()
                        .verticalScroll(rememberScrollState())
                ) {
                    AsyncImage(
                        model = meal.imageUrl,
                        contentDescription = meal.title,
                        contentScale = ContentScale.Crop,
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(250.dp)
                    )

                    Column(
                        modifier = Modifier.padding(16.dp)
                    ) {
                        Text(
                            text = meal.title,
                            style = MaterialTheme.typography.headlineSmall
                        )

                        Text(
                            text = "Categorie : ${meal.category.ifBlank { "Non precisee" }}",
                            color = Color.Gray,
                            modifier = Modifier.padding(top = 4.dp)
                        )

                        Text(
                            text = "Origine : ${meal.area.ifBlank { "Non precisee" }}",
                            color = Color.Gray,
                            modifier = Modifier.padding(top = 2.dp)
                        )

                        Text(
                            text = meal.ingredients.joinToString("\n"),
                            modifier = Modifier.padding(top = 16.dp)
                        )

                        if (meal.instructions.isNotBlank()) {
                            Text(
                                text = meal.instructions,
                                modifier = Modifier.padding(top = 16.dp)
                            )
                        }

                        Button(
                            onClick = onBack,
                            modifier = Modifier.padding(top = 20.dp)
                        ) {
                            Text("Retour")
                        }
                    }
                }
            }
        }
    }
}
