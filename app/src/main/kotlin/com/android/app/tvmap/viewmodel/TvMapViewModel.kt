package com.android.app.tvmap.viewmodel

import android.Manifest
import android.content.Context
import android.content.pm.PackageManager
import android.location.Location
import android.location.LocationManager
import androidx.core.content.ContextCompat
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.android.app.tvmap.model.LocationCategory
import com.android.app.tvmap.model.LocationPoint
import com.android.app.tvmap.model.MapDataRepository
import com.android.app.tvmap.model.MapLayerType
import com.android.app.tvmap.model.MapOverlay
import com.android.app.tvmap.model.NavigationRoute
import com.android.app.tvmap.model.OnlinePlaceSearchRepository
import com.android.app.tvmap.model.StreetViewState
import com.android.app.tvmap.model.StreetViewTimeOfDay
import com.android.app.tvmap.model.TvInteractionMode
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asSharedFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import java.util.Locale
import kotlin.math.cos
import kotlin.math.max
import kotlin.math.min
import kotlin.math.sin

data class TvMapUiState(
    val latitude: Double = 48.8584,
    val longitude: Double = 2.2945,
    val zoom: Float = 14f,
    val activeLayer: MapLayerType = MapLayerType.STANDARD,
    val activeOverlays: Set<MapOverlay> = setOf(MapOverlay.LANDMARKS, MapOverlay.GRID),
    val interactionMode: TvInteractionMode = TvInteractionMode.MENU_FOCUS,
    val selectedLocation: LocationPoint? = MapDataRepository.curatedLocations[1],
    val selectedCategory: LocationCategory = LocationCategory.ALL,
    val searchQuery: String = "",
    val isSearchingOnline: Boolean = false,
    val recentSearches: List<String> = listOf("Paris", "Dhaka", "Coffee", "Taj Mahal"),
    val favoriteIds: Set<String> = setOf("eiffel_tower", "coffee_north_end"),
    val showFavoritesOnly: Boolean = false,
    val sortByDistance: Boolean = false,
    val activeRoute: NavigationRoute? = null,
    val isDetailsOpen: Boolean = false,
    val isLayersMenuOpen: Boolean = false,
    val isRoutePlannerOpen: Boolean = false,
    val routeOrigin: LocationPoint? = MapDataRepository.curatedLocations[0],
    val routeDestination: LocationPoint? = MapDataRepository.curatedLocations[1],
    val allLocations: List<LocationPoint> = MapDataRepository.curatedLocations,
    val filteredLocations: List<LocationPoint> = MapDataRepository.curatedLocations,
    val streetView: StreetViewState = StreetViewState()
)

class TvMapViewModel : ViewModel() {

    private val _uiState = MutableStateFlow(TvMapUiState())
    val uiState: StateFlow<TvMapUiState> = _uiState.asStateFlow()

    private val _toastEvents = MutableSharedFlow<String>()
    val toastEvents: SharedFlow<String> = _toastEvents.asSharedFlow()

    private var cameraAnimationJob: Job? = null
    private var onlineSearchJob: Job? = null

    @Volatile
    var isHoldingForward: Boolean = false
        private set

    @Volatile
    var isHoldingBackward: Boolean = false
        private set

    @Volatile
    var isHoldingTurnLeft: Boolean = false
        private set

    @Volatile
    var isHoldingTurnRight: Boolean = false
        private set

    private var pendingForwardImpulseMeters: Float = 0f
    private var pendingTurnImpulseDegrees: Float = 0f

    init {
        updateFilteredLocations()
    }

    fun toggleInteractionMode() {
        _uiState.update { current ->
            if (current.streetView.isActive) {
                return@update current
            }
            val nextMode = if (current.interactionMode == TvInteractionMode.MAP_PAN) {
                TvInteractionMode.MENU_FOCUS
            } else {
                TvInteractionMode.MAP_PAN
            }
            current.copy(interactionMode = nextMode)
        }
    }

    fun setInteractionMode(mode: TvInteractionMode) {
        _uiState.update { it.copy(interactionMode = mode) }
    }

    fun panBy(dxPercent: Float, dyPercent: Float) {
        val currentZoom = _uiState.value.zoom
        val scaleFactor = 180.0 / Math.pow(2.0, currentZoom.toDouble())
        val deltaLng = dxPercent * scaleFactor * 0.4
        val deltaLat = -dyPercent * scaleFactor * 0.4

        _uiState.update { current ->
            val newLat = (current.latitude + deltaLat).coerceIn(-85.0, 85.0)
            var newLng = current.longitude + deltaLng
            if (newLng > 180.0) newLng -= 360.0
            if (newLng < -180.0) newLng += 360.0
            current.copy(latitude = newLat, longitude = newLng)
        }
    }

    fun zoomIn() {
        _uiState.update { current ->
            val newZoom = min(19f, current.zoom + 1f)
            current.copy(zoom = newZoom)
        }
    }

    fun zoomOut() {
        _uiState.update { current ->
            val newZoom = max(2f, current.zoom - 1f)
            current.copy(zoom = newZoom)
        }
    }

    fun setLayer(layer: MapLayerType) {
        _uiState.update { it.copy(activeLayer = layer) }
    }

    fun toggleOverlay(overlay: MapOverlay) {
        _uiState.update { current ->
            val newOverlays = if (current.activeOverlays.contains(overlay)) {
                current.activeOverlays - overlay
            } else {
                current.activeOverlays + overlay
            }
            current.copy(activeOverlays = newOverlays)
        }
    }

    fun selectCategory(category: LocationCategory) {
        _uiState.update {
            it.copy(
                selectedCategory = category,
                searchQuery = "",
                showFavoritesOnly = false
            )
        }
        updateFilteredLocations()
    }

    fun toggleFavorite(locationId: String) {
        _uiState.update { current ->
            val updated = if (current.favoriteIds.contains(locationId)) {
                current.favoriteIds - locationId
            } else {
                current.favoriteIds + locationId
            }
            current.copy(favoriteIds = updated)
        }
        updateFilteredLocations()
    }

    fun toggleShowFavoritesOnly() {
        _uiState.update { it.copy(showFavoritesOnly = !it.showFavoritesOnly) }
        updateFilteredLocations()
    }

    fun toggleSortByDistance() {
        _uiState.update { it.copy(sortByDistance = !it.sortByDistance) }
        updateFilteredLocations()
    }

    fun setSearchQuery(query: String) {
        _uiState.update { it.copy(searchQuery = query) }
        updateFilteredLocations()

        val coords = MapDataRepository.parseCoordinates(query)
        if (coords != null) {
            jumpToCoordinates(coords.first, coords.second, "Pinned Location (${String.format(Locale.US, "%.4f, %.4f", coords.first, coords.second)})")
            return
        }

        onlineSearchJob?.cancel()
        val trimmed = query.trim()
        if (trimmed.length >= 3) {
            onlineSearchJob = viewModelScope.launch {
                delay(550)
                _uiState.update { it.copy(isSearchingOnline = true) }
                val onlineMatches = OnlinePlaceSearchRepository.searchOnline(trimmed)
                _uiState.update { current ->
                    val merged = (current.allLocations.filter { !it.isRemoteSearchResult } + onlineMatches)
                        .distinctBy { it.id }
                    current.copy(
                        allLocations = merged,
                        isSearchingOnline = false
                    )
                }
                updateFilteredLocations()
            }
        } else {
            _uiState.update { it.copy(isSearchingOnline = false) }
        }
    }

    fun submitSearchQuery() {
        val trimmed = _uiState.value.searchQuery.trim()
        if (trimmed.isEmpty()) return

        _uiState.update { current ->
            val updatedRecent = (listOf(trimmed) + current.recentSearches)
                .distinct()
                .take(6)
            current.copy(recentSearches = updatedRecent)
        }

        val matches = _uiState.value.filteredLocations
        if (matches.isNotEmpty()) {
            flyToLocation(matches.first())
        }
    }

    fun jumpToCoordinates(lat: Double, lng: Double, label: String) {
        val customPin = LocationPoint(
            id = "custom_coord_${lat}_${lng}",
            name = label,
            city = "Coordinates",
            country = "Custom Pin",
            latitude = lat,
            longitude = lng,
            defaultZoom = 15f,
            category = LocationCategory.CITIES,
            description = "Direct coordinate pin at ${String.format(Locale.US, "%.4f°N, %.4f°E", lat, lng)}",
            trivia = "Press Street View to walk around these exact coordinates.",
            elevationMeters = 15,
            imageUrl = "https://images.unsplash.com/photo-1524661135-423995f22d0b?w=600&auto=format&fit=crop&q=80",
            plusCode = String.format(Locale.US, "%.4f, %.4f", lat, lng),
            rating = 5.0
        )
        _uiState.update { current ->
            val updated = (listOf(customPin) + current.allLocations).distinctBy { it.id }
            current.copy(allLocations = updated)
        }
        updateFilteredLocations()
        flyToLocation(customPin)
    }

    fun quickSearchCategory(category: LocationCategory, keyword: String) {
        _uiState.update {
            it.copy(
                selectedCategory = category,
                searchQuery = keyword,
                showFavoritesOnly = false
            )
        }
        updateFilteredLocations()

        val matches = _uiState.value.filteredLocations
        if (matches.isNotEmpty()) {
            flyToLocation(matches.first())
        }
    }

    private fun updateFilteredLocations() {
        val state = _uiState.value
        val query = state.searchQuery.trim().lowercase()
        val cat = state.selectedCategory

        var filtered = state.allLocations.filter { loc ->
            val matchesFav = !state.showFavoritesOnly || state.favoriteIds.contains(loc.id)
            val matchesCategory = (cat == LocationCategory.ALL || loc.category == cat || loc.isRemoteSearchResult)
            val matchesQuery = query.isEmpty() ||
                    loc.name.lowercase().contains(query) ||
                    loc.city.lowercase().contains(query) ||
                    loc.country.lowercase().contains(query) ||
                    loc.category.label.lowercase().contains(query) ||
                    loc.description.lowercase().contains(query) ||
                    loc.plusCode.lowercase().contains(query)
            matchesFav && matchesCategory && matchesQuery
        }

        if (state.sortByDistance) {
            val refLat = state.latitude
            val refLng = state.longitude
            filtered = filtered.sortedBy { loc ->
                MapDataRepository.distanceKmBetween(refLat, refLng, loc.latitude, loc.longitude)
            }
        }

        _uiState.update { it.copy(filteredLocations = filtered) }
    }

    fun enterStreetView(targetLocation: LocationPoint? = _uiState.value.selectedLocation) {
        val lat = targetLocation?.latitude ?: _uiState.value.latitude
        val lng = targetLocation?.longitude ?: _uiState.value.longitude
        val street = when {
            targetLocation?.id == "eiffel_tower" -> "Champ de Mars Avenue"
            targetLocation?.id == "taj_mahal" -> "Taj East Gate Road"
            targetLocation?.id == "tokyo_shibuya" -> "Shibuya Center-Gai"
            targetLocation?.id == "shop_fifth_ave" -> "Fifth Avenue"
            targetLocation?.id == "coffee_north_end" -> "Gulshan Avenue"
            targetLocation?.city == "Dhaka" -> "Gulshan-Banani Road"
            targetLocation != null -> "${targetLocation.name} Boulevard"
            else -> "Explorer Boulevard"
        }
        val area = if (targetLocation != null) "${targetLocation.city}, ${targetLocation.country}" else "World Explorer"
        val initialTime = if (_uiState.value.activeLayer == MapLayerType.NIGHT) {
            StreetViewTimeOfDay.NIGHT_CITY
        } else {
            StreetViewTimeOfDay.DAYLIGHT
        }

        clearAllStreetViewHolds()

        _uiState.update { current ->
            current.copy(
                interactionMode = TvInteractionMode.STREET_VIEW,
                isDetailsOpen = false,
                isLayersMenuOpen = false,
                isRoutePlannerOpen = false,
                streetView = StreetViewState(
                    isActive = true,
                    worldX = 0f,
                    worldZ = 0f,
                    yawDegrees = 0f,
                    walkPhase = 0f,
                    strideSpeedMps = 0f,
                    turnSpeedDegPerSec = 0f,
                    isPaused = false,
                    timeOfDay = initialTime,
                    streetName = street,
                    areaLabel = area,
                    baseLatitude = lat,
                    baseLongitude = lng,
                    currentLatitude = lat,
                    currentLongitude = lng,
                    activeInputLabel = "Ready — Hold ▲ Walk / ▼ Back / ◀ ▶ Turn",
                    totalDistanceWalkedMeters = 0f,
                    activeLocationId = targetLocation?.id
                )
            )
        }
    }

    fun exitStreetView() {
        clearAllStreetViewHolds()
        val sv = _uiState.value.streetView
        _uiState.update { current ->
            current.copy(
                latitude = if (sv.isActive) sv.currentLatitude else current.latitude,
                longitude = if (sv.isActive) sv.currentLongitude else current.longitude,
                interactionMode = TvInteractionMode.MENU_FOCUS,
                streetView = current.streetView.copy(isActive = false)
            )
        }
    }

    fun clearAllStreetViewHolds() {
        isHoldingForward = false
        isHoldingBackward = false
        isHoldingTurnLeft = false
        isHoldingTurnRight = false
        pendingForwardImpulseMeters = 0f
        pendingTurnImpulseDegrees = 0f
    }

    fun setStreetViewForwardHeld(held: Boolean) {
        if (held && !isHoldingForward) {
            pendingForwardImpulseMeters = max(pendingForwardImpulseMeters, 0.75f)
        }
        isHoldingForward = held
    }

    fun setStreetViewBackwardHeld(held: Boolean) {
        if (held && !isHoldingBackward) {
            pendingForwardImpulseMeters = min(pendingForwardImpulseMeters, -0.75f)
        }
        isHoldingBackward = held
    }

    fun setStreetViewTurnLeftHeld(held: Boolean) {
        if (held && !isHoldingTurnLeft) {
            pendingTurnImpulseDegrees = min(pendingTurnImpulseDegrees, -12f)
        }
        isHoldingTurnLeft = held
    }

    fun setStreetViewTurnRightHeld(held: Boolean) {
        if (held && !isHoldingTurnRight) {
            pendingTurnImpulseDegrees = max(pendingTurnImpulseDegrees, 12f)
        }
        isHoldingTurnRight = held
    }

    fun tapStreetViewStep(forward: Boolean) {
        pendingForwardImpulseMeters = if (forward) 1.1f else -0.95f
    }

    fun tapStreetViewTurn(right: Boolean) {
        pendingTurnImpulseDegrees = if (right) 18f else -18f
    }

    fun toggleStreetViewPause() {
        _uiState.update { current ->
            val paused = !current.streetView.isPaused
            current.copy(
                streetView = current.streetView.copy(
                    isPaused = paused,
                    activeInputLabel = if (paused) "Paused — Press OK to Resume" else "Ready — Hold ▲ Walk / ▼ Back / ◀ ▶ Turn"
                )
            )
        }
    }

    fun cycleStreetViewTimeOfDay() {
        _uiState.update { current ->
            val values = StreetViewTimeOfDay.values()
            val next = values[(current.streetView.timeOfDay.ordinal + 1) % values.size]
            current.copy(streetView = current.streetView.copy(timeOfDay = next))
        }
    }

    fun stepStreetViewFrame(dtSeconds: Float) {
        val current = _uiState.value
        val sv = current.streetView
        if (!sv.isActive || sv.isPaused) return

        val dt = dtSeconds.coerceIn(0.001f, 0.08f)

        val targetSpeed = when {
            isHoldingForward && !isHoldingBackward -> 1.85f
            isHoldingBackward && !isHoldingForward -> -1.30f
            pendingForwardImpulseMeters > 0.02f -> {
                val consume = min(pendingForwardImpulseMeters, 1.85f * dt)
                pendingForwardImpulseMeters -= consume
                1.65f
            }
            pendingForwardImpulseMeters < -0.02f -> {
                val consume = max(pendingForwardImpulseMeters, -1.35f * dt)
                pendingForwardImpulseMeters -= consume
                -1.25f
            }
            else -> {
                pendingForwardImpulseMeters = 0f
                0f
            }
        }

        val accelRate = if (targetSpeed != 0f) 7.5f else 10.0f
        val newSpeed = sv.strideSpeedMps + (targetSpeed - sv.strideSpeedMps) * min(1f, accelRate * dt)

        val targetTurnRate = when {
            isHoldingTurnRight && !isHoldingTurnLeft -> 68f
            isHoldingTurnLeft && !isHoldingTurnRight -> -68f
            pendingTurnImpulseDegrees > 0.4f -> {
                val consume = min(pendingTurnImpulseDegrees, 75f * dt)
                pendingTurnImpulseDegrees -= consume
                65f
            }
            pendingTurnImpulseDegrees < -0.4f -> {
                val consume = max(pendingTurnImpulseDegrees, -75f * dt)
                pendingTurnImpulseDegrees -= consume
                -65f
            }
            else -> {
                pendingTurnImpulseDegrees = 0f
                0f
            }
        }
        val newTurnRate = sv.turnSpeedDegPerSec + (targetTurnRate - sv.turnSpeedDegPerSec) * min(1f, 11f * dt)

        if (kotlin.math.abs(newSpeed) < 0.005f && kotlin.math.abs(newTurnRate) < 0.05f &&
            sv.strideSpeedMps == 0f && sv.turnSpeedDegPerSec == 0f
        ) {
            return
        }

        val cleanedSpeed = if (kotlin.math.abs(newSpeed) < 0.005f && targetSpeed == 0f) 0f else newSpeed
        val cleanedTurn = if (kotlin.math.abs(newTurnRate) < 0.05f && targetTurnRate == 0f) 0f else newTurnRate

        var newYaw = (sv.yawDegrees + cleanedTurn * dt) % 360f
        if (newYaw < 0f) newYaw += 360f

        val yawRad = Math.toRadians(newYaw.toDouble())
        val stepDist = cleanedSpeed * dt
        val newX = sv.worldX + (sin(yawRad) * stepDist).toFloat()
        val newZ = sv.worldZ + (cos(yawRad) * stepDist).toFloat()

        val newWalkPhase = if (kotlin.math.abs(cleanedSpeed) > 0.02f) {
            sv.walkPhase + stepDist * 5.2f
        } else {
            sv.walkPhase
        }

        val latDelta = newZ / 111320.0
        val metersPerLngDeg = max(10000.0, 111320.0 * cos(Math.toRadians(sv.baseLatitude)))
        val lngDelta = newX / metersPerLngDeg
        val updatedLat = (sv.baseLatitude + latDelta).coerceIn(-85.0, 85.0)
        val updatedLng = sv.baseLongitude + lngDelta

        val statusLabel = when {
            isHoldingForward && isHoldingTurnRight -> "Walking & Turning Right ↗"
            isHoldingForward && isHoldingTurnLeft -> "Walking & Turning Left ↖"
            isHoldingBackward && isHoldingTurnRight -> "Stepping Back & Turning Right ↘"
            isHoldingBackward && isHoldingTurnLeft -> "Stepping Back & Turning Left ↙"
            cleanedSpeed > 0.1f -> "Walking Forward (${String.format(Locale.US, "%.1f", cleanedSpeed)} m/s)"
            cleanedSpeed < -0.1f -> "Walking Backward (${String.format(Locale.US, "%.1f", -cleanedSpeed)} m/s)"
            cleanedTurn > 2f -> "Turning Right →"
            cleanedTurn < -2f -> "← Turning Left"
            else -> "Ready — Hold ▲ Walk / ▼ Back / ◀ ▶ Turn"
        }

        _uiState.update { state ->
            state.copy(
                latitude = updatedLat,
                longitude = updatedLng,
                streetView = sv.copy(
                    worldX = newX,
                    worldZ = newZ,
                    yawDegrees = newYaw,
                    walkPhase = newWalkPhase,
                    strideSpeedMps = cleanedSpeed,
                    turnSpeedDegPerSec = cleanedTurn,
                    currentLatitude = updatedLat,
                    currentLongitude = updatedLng,
                    activeInputLabel = statusLabel,
                    totalDistanceWalkedMeters = sv.totalDistanceWalkedMeters + kotlin.math.abs(stepDist)
                )
            )
        }
    }

    fun detectAndShowTvLocation(context: Context): String {
        val fineGranted = ContextCompat.checkSelfPermission(
            context,
            Manifest.permission.ACCESS_FINE_LOCATION
        ) == PackageManager.PERMISSION_GRANTED
        val coarseGranted = ContextCompat.checkSelfPermission(
            context,
            Manifest.permission.ACCESS_COARSE_LOCATION
        ) == PackageManager.PERMISSION_GRANTED

        var bestLocation: Location? = null
        if (fineGranted || coarseGranted) {
            try {
                val locationManager = context.getSystemService(Context.LOCATION_SERVICE) as? LocationManager
                if (locationManager != null) {
                    val providers = listOf(
                        LocationManager.GPS_PROVIDER,
                        LocationManager.NETWORK_PROVIDER,
                        LocationManager.PASSIVE_PROVIDER
                    )
                    for (provider in providers) {
                        try {
                            if (locationManager.isProviderEnabled(provider)) {
                                val loc = locationManager.getLastKnownLocation(provider)
                                if (loc != null && (bestLocation == null || loc.accuracy < bestLocation.accuracy)) {
                                    bestLocation = loc
                                }
                            }
                        } catch (_: Exception) {
                        }
                    }
                }
            } catch (_: SecurityException) {
            }
        }

        val targetLocation: LocationPoint
        val toastMessage: String

        if (bestLocation != null) {
            val lat = bestLocation.latitude
            val lng = bestLocation.longitude
            val coordStr = String.format(Locale.US, "%.4f, %.4f", lat, lng)

            val tvLoc = LocationPoint(
                id = "tv_detected_live_location",
                name = "Android TV Location",
                city = "Local TV Area",
                country = "Connected Device",
                latitude = lat,
                longitude = lng,
                defaultZoom = 15f,
                category = LocationCategory.CITIES,
                description = "Live detected location of this Android TV device ($coordStr).",
                trivia = "Location permission used directly to find nearby coffee, restaurants, and other places.",
                elevationMeters = 15,
                imageUrl = "https://images.unsplash.com/photo-1584551246679-0daf3d275d0f?w=600&auto=format&fit=crop&q=80",
                plusCode = coordStr,
                rating = 5.0
            )

            val nearbyCoffee = LocationPoint(
                id = "nearby_coffee_spot",
                name = "Nearby Espresso & Coffee Cafe",
                city = "Local TV Area",
                country = "Connected Device",
                latitude = lat + 0.0035,
                longitude = lng + 0.0028,
                defaultZoom = 15f,
                category = LocationCategory.COFFEE,
                description = "Freshly brewed specialty coffee and cafe near your Android TV location.",
                trivia = "Easily discoverable using Android TV location permissions.",
                elevationMeters = 16,
                imageUrl = "https://images.unsplash.com/photo-1501339847302-ac426a4a7cbb?w=600&auto=format&fit=crop&q=80",
                plusCode = "Local Coffee ($coordStr)",
                rating = 4.8
            )

            val nearbyRestaurant = LocationPoint(
                id = "nearby_restaurant_spot",
                name = "Nearby Heritage Restaurant",
                city = "Local TV Area",
                country = "Connected Device",
                latitude = lat - 0.0025,
                longitude = lng + 0.0040,
                defaultZoom = 15f,
                category = LocationCategory.RESTAURANTS,
                description = "Authentic meals, dining, and delicacies near your Android TV location.",
                trivia = "Quickly accessible via Android TV location coordinates.",
                elevationMeters = 15,
                imageUrl = "https://images.unsplash.com/photo-1517248135467-4c7edcad34c4?w=600&auto=format&fit=crop&q=80",
                plusCode = "Local Restaurant ($coordStr)",
                rating = 4.9
            )

            _uiState.update { current ->
                val updatedList = (listOf(tvLoc, nearbyCoffee, nearbyRestaurant) + current.allLocations)
                    .distinctBy { it.id }
                current.copy(allLocations = updatedList)
            }
            updateFilteredLocations()

            targetLocation = tvLoc
            toastMessage = "Android TV Location: $coordStr (Showing nearby Coffee & Restaurants)"
        } else {
            targetLocation = MapDataRepository.myDeviceLocation
            toastMessage = "Your current location is ${targetLocation.plusCode}"
        }

        flyToLocation(targetLocation)
        _uiState.update { it.copy(selectedLocation = targetLocation) }

        viewModelScope.launch {
            _toastEvents.emit(toastMessage)
        }
        return toastMessage
    }

    fun showCurrentLocation(): String {
        val location = MapDataRepository.myDeviceLocation
        flyToLocation(location)
        _uiState.update { it.copy(selectedLocation = location) }

        val toastMessage = "Your current location is ${location.plusCode}"
        viewModelScope.launch {
            _toastEvents.emit(toastMessage)
        }
        return toastMessage
    }

    fun flyToLocation(location: LocationPoint) {
        cameraAnimationJob?.cancel()
        _uiState.update { it.copy(selectedLocation = location, isDetailsOpen = false) }

        cameraAnimationJob = viewModelScope.launch {
            val startLat = _uiState.value.latitude
            val startLng = _uiState.value.longitude
            val startZoom = _uiState.value.zoom
            val targetLat = location.latitude
            val targetLng = location.longitude
            val targetZoom = location.defaultZoom

            val steps = 20
            for (i in 1..steps) {
                val fraction = i.toFloat() / steps
                val eased = if (fraction < 0.5f) {
                    2 * fraction * fraction
                } else {
                    -1 + (4 - 2 * fraction) * fraction
                }

                val currentLat = startLat + (targetLat - startLat) * eased
                val currentLng = startLng + (targetLng - startLng) * eased
                val currentZ = startZoom + (targetZoom - startZoom) * eased

                _uiState.update {
                    it.copy(
                        latitude = currentLat,
                        longitude = currentLng,
                        zoom = currentZ
                    )
                }
                delay(16)
            }
        }
    }

    fun setDetailsOpen(isOpen: Boolean) {
        _uiState.update { it.copy(isDetailsOpen = isOpen) }
    }

    fun setLayersMenuOpen(isOpen: Boolean) {
        _uiState.update { it.copy(isLayersMenuOpen = isOpen) }
    }

    fun setRoutePlannerOpen(isOpen: Boolean) {
        _uiState.update { it.copy(isRoutePlannerOpen = isOpen) }
    }

    fun setRouteOrigin(location: LocationPoint) {
        _uiState.update { it.copy(routeOrigin = location) }
        recalculateRoute()
    }

    fun setRouteDestination(location: LocationPoint) {
        _uiState.update { it.copy(routeDestination = location) }
        recalculateRoute()
    }

    private fun recalculateRoute() {
        if (_uiState.value.activeRoute != null) {
            calculateRouteBetweenPoints()
        }
    }

    fun calculateRouteBetweenPoints() {
        val origin = _uiState.value.routeOrigin ?: MapDataRepository.curatedLocations[0]
        val dest = _uiState.value.routeDestination ?: MapDataRepository.curatedLocations[1]
        val route = MapDataRepository.calculateSampleRoute(origin, dest)
        _uiState.update { it.copy(activeRoute = route, isRoutePlannerOpen = false) }

        val midLat = (origin.latitude + dest.latitude) / 2
        val midLng = (origin.longitude + dest.longitude) / 2
        _uiState.update {
            it.copy(
                latitude = midLat,
                longitude = midLng,
                zoom = 4f
            )
        }
    }

    fun clearActiveRoute() {
        _uiState.update { it.copy(activeRoute = null) }
    }

    fun resetToWorldView() {
        cameraAnimationJob?.cancel()
        _uiState.update {
            it.copy(
                latitude = 20.0,
                longitude = 0.0,
                zoom = 3f,
                selectedLocation = null
            )
        }
    }
}
