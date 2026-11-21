package com.android.app.tvmap

import com.android.app.tvmap.model.LocationCategory
import com.android.app.tvmap.model.MapDataRepository
import com.android.app.tvmap.model.TvInteractionMode
import com.android.app.tvmap.viewmodel.TvMapViewModel
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Test

class ExampleUnitTest {
    @Test
    fun addition_isCorrect() {
        assertEquals(4, 2 + 2)
    }

    @Test
    fun testTvMapViewModelPanningAndZoom() {
        val viewModel = TvMapViewModel()
        val initialZoom = viewModel.uiState.value.zoom
        viewModel.zoomIn()
        assertEquals(initialZoom + 1f, viewModel.uiState.value.zoom)

        viewModel.zoomOut()
        assertEquals(initialZoom, viewModel.uiState.value.zoom)

        val initialLat = viewModel.uiState.value.latitude
        viewModel.panBy(0f, 1f)
        assertTrue(viewModel.uiState.value.latitude != initialLat)
    }

    @Test
    fun testTvInteractionModeToggle() {
        val viewModel = TvMapViewModel()
        assertEquals(TvInteractionMode.MENU_FOCUS, viewModel.uiState.value.interactionMode)

        viewModel.toggleInteractionMode()
        assertEquals(TvInteractionMode.MAP_PAN, viewModel.uiState.value.interactionMode)

        viewModel.toggleInteractionMode()
        assertEquals(TvInteractionMode.MENU_FOCUS, viewModel.uiState.value.interactionMode)
    }

    @Test
    fun testShowCurrentLocationMessageAndCoordinates() {
        val viewModel = TvMapViewModel()
        val toastMessage = viewModel.showCurrentLocation()

        assertEquals("Your current location is PBW+QJJG, Dhaka 1318, Bangladesh", toastMessage)
        assertEquals("my_current_location", viewModel.uiState.value.selectedLocation?.id)
        assertEquals("Dhaka", viewModel.uiState.value.selectedLocation?.city)
        assertEquals("Bangladesh", viewModel.uiState.value.selectedLocation?.country)
    }

    @Test
    fun testQuickSearchCategoriesForRestaurantsCoffeeShopsSupermarketsAndShowrooms() {
        val viewModel = TvMapViewModel()

        viewModel.quickSearchCategory(LocationCategory.RESTAURANTS, "Restaurant")
        assertTrue(viewModel.uiState.value.filteredLocations.any { it.category == LocationCategory.RESTAURANTS })

        viewModel.quickSearchCategory(LocationCategory.COFFEE, "Coffee")
        assertTrue(viewModel.uiState.value.filteredLocations.any { it.category == LocationCategory.COFFEE })

        viewModel.quickSearchCategory(LocationCategory.SHOPS, "Shop")
        assertTrue(viewModel.uiState.value.filteredLocations.any { it.category == LocationCategory.SHOPS })

        viewModel.quickSearchCategory(LocationCategory.SUPERMARKETS, "Supermarket")
        assertTrue(viewModel.uiState.value.filteredLocations.any { it.category == LocationCategory.SUPERMARKETS })

        viewModel.quickSearchCategory(LocationCategory.SHOWROOMS, "Showroom")
        assertTrue(viewModel.uiState.value.filteredLocations.any { it.category == LocationCategory.SHOWROOMS })
    }

    @Test
    fun testRouteCalculation() {
        val paris = MapDataRepository.curatedLocations.first { it.id == "eiffel_tower" }
        val tokyo = MapDataRepository.curatedLocations.first { it.id == "tokyo_shibuya" }
        val route = MapDataRepository.calculateSampleRoute(paris, tokyo)

        assertNotNull(route)
        assertTrue(route.distanceKm > 9000.0)
        assertTrue(route.flightHours > 10.0)
    }
}
