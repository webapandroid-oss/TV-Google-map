package com.android.app.tvmap

import android.content.Context
import androidx.test.core.app.ApplicationProvider
import com.android.app.tvmap.model.LocationCategory
import com.android.app.tvmap.model.MapDataRepository
import com.android.app.tvmap.model.MapLayerType
import com.android.app.tvmap.model.TvInteractionMode
import com.android.app.tvmap.viewmodel.TvMapViewModel
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class ExampleRobolectricTest {

    @Test
    fun `read string from context`() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val appName = context.getString(R.string.app_name)
        assertEquals("TV Google Map", appName)
    }

    @Test
    fun `test tv map view model panning and zoom`() {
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
    fun `test tv interaction mode toggle`() {
        val viewModel = TvMapViewModel()
        assertEquals(TvInteractionMode.MENU_FOCUS, viewModel.uiState.value.interactionMode)

        viewModel.toggleInteractionMode()
        assertEquals(TvInteractionMode.MAP_PAN, viewModel.uiState.value.interactionMode)

        viewModel.toggleInteractionMode()
        assertEquals(TvInteractionMode.MENU_FOCUS, viewModel.uiState.value.interactionMode)
    }

    @Test
    fun `test show current location message and coordinates`() {
        val viewModel = TvMapViewModel()
        val toastMessage = viewModel.showCurrentLocation()

        assertEquals("Your current location is PBW+QJJG, Dhaka 1318, Bangladesh", toastMessage)
        assertEquals("my_current_location", viewModel.uiState.value.selectedLocation?.id)
        assertEquals("Dhaka", viewModel.uiState.value.selectedLocation?.city)
        assertEquals("Bangladesh", viewModel.uiState.value.selectedLocation?.country)
    }

    @Test
    fun `test street view hold forward walks straight and updates gps`() {
        val viewModel = TvMapViewModel()
        val startLoc = MapDataRepository.curatedLocations.first { it.id == "eiffel_tower" }
        viewModel.enterStreetView(startLoc)
        assertTrue(viewModel.uiState.value.streetView.isActive)

        viewModel.setStreetViewForwardHeld(true)
        repeat(20) { viewModel.stepStreetViewFrame(0.05f) }
        viewModel.setStreetViewForwardHeld(false)

        val sv = viewModel.uiState.value.streetView
        assertTrue(sv.worldZ > 1.0f)
        assertTrue(sv.currentLatitude > sv.baseLatitude)
        assertTrue(sv.totalDistanceWalkedMeters > 1.0f)
    }

    @Test
    fun `test street view hold backward walks back smoothly`() {
        val viewModel = TvMapViewModel()
        val startLoc = MapDataRepository.curatedLocations.first { it.id == "eiffel_tower" }
        viewModel.enterStreetView(startLoc)

        viewModel.setStreetViewBackwardHeld(true)
        repeat(20) { viewModel.stepStreetViewFrame(0.05f) }
        viewModel.setStreetViewBackwardHeld(false)

        val sv = viewModel.uiState.value.streetView
        assertTrue(sv.worldZ < -0.5f)
        assertTrue(sv.currentLatitude < sv.baseLatitude)
    }

    @Test
    fun `test street view hold right and left turns heading smoothly`() {
        val viewModel = TvMapViewModel()
        viewModel.enterStreetView()

        viewModel.setStreetViewTurnRightHeld(true)
        repeat(15) { viewModel.stepStreetViewFrame(0.05f) }
        viewModel.setStreetViewTurnRightHeld(false)
        val yawAfterRight = viewModel.uiState.value.streetView.yawDegrees
        assertTrue(yawAfterRight > 20f && yawAfterRight < 180f)

        viewModel.setStreetViewTurnLeftHeld(true)
        repeat(30) { viewModel.stepStreetViewFrame(0.05f) }
        viewModel.setStreetViewTurnLeftHeld(false)
        val yawAfterLeft = viewModel.uiState.value.streetView.yawDegrees
        assertTrue(yawAfterLeft > 180f || yawAfterLeft < yawAfterRight)

        viewModel.exitStreetView()
        assertFalse(viewModel.uiState.value.streetView.isActive)
    }

    @Test
    fun `test satellite view favorites distance sorting and coordinate search`() {
        val viewModel = TvMapViewModel()
        viewModel.setLayer(MapLayerType.SATELLITE)
        assertEquals(MapLayerType.SATELLITE, viewModel.uiState.value.activeLayer)

        viewModel.toggleFavorite("taj_mahal")
        assertTrue(viewModel.uiState.value.favoriteIds.contains("taj_mahal"))

        viewModel.toggleSortByDistance()
        assertTrue(viewModel.uiState.value.sortByDistance)

        val parsed = MapDataRepository.parseCoordinates("23.8103, 90.4125")
        assertNotNull(parsed)
        assertEquals(23.8103, parsed!!.first, 0.0001)
    }

    @Test
    fun `test quick search categories for restaurants coffee shops supermarkets and showrooms`() {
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
    fun `test route calculation`() {
        val paris = MapDataRepository.curatedLocations.first { it.id == "eiffel_tower" }
        val tokyo = MapDataRepository.curatedLocations.first { it.id == "tokyo_shibuya" }
        val route = MapDataRepository.calculateSampleRoute(paris, tokyo)

        assertNotNull(route)
        assertTrue(route.distanceKm > 9000.0)
        assertTrue(route.flightHours > 10.0)
    }
}
