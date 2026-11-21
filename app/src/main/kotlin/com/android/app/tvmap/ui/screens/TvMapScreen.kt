package com.android.app.tvmap.ui.screens

import android.Manifest
import android.content.pm.PackageManager
import android.view.KeyEvent
import android.widget.Toast
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.focusable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Directions
import androidx.compose.material.icons.filled.DirectionsCar
import androidx.compose.material.icons.filled.History
import androidx.compose.material.icons.filled.Info
import androidx.compose.material.icons.filled.Layers
import androidx.compose.material.icons.filled.LocalCafe
import androidx.compose.material.icons.filled.NearMe
import androidx.compose.material.icons.filled.Public
import androidx.compose.material.icons.filled.Restaurant
import androidx.compose.material.icons.filled.SatelliteAlt
import androidx.compose.material.icons.filled.ShoppingBag
import androidx.compose.material.icons.filled.ShoppingCart
import androidx.compose.material.icons.filled.Star
import androidx.compose.material.icons.filled.Streetview
import androidx.compose.material.icons.filled.Tv
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.input.key.onKeyEvent
import androidx.compose.ui.input.key.onPreviewKeyEvent
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.content.ContextCompat
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.android.app.tvmap.model.LocationCategory
import com.android.app.tvmap.model.MapDataRepository
import com.android.app.tvmap.model.MapLayerType
import com.android.app.tvmap.model.TvInteractionMode
import com.android.app.tvmap.ui.components.OnScreenDpad
import com.android.app.tvmap.ui.components.TvAutoKeyboardSearchBox
import com.android.app.tvmap.ui.components.TvCurrentLocationBottomBar
import com.android.app.tvmap.ui.components.TvFocusButton
import com.android.app.tvmap.ui.components.TvLayersDialog
import com.android.app.tvmap.ui.components.TvLocationCard
import com.android.app.tvmap.ui.components.TvLocationDetailDialog
import com.android.app.tvmap.ui.components.TvQuickSearchOptionPill
import com.android.app.tvmap.ui.components.TvRemoteControlGuide
import com.android.app.tvmap.ui.components.TvRoutePlannerDialog
import com.android.app.tvmap.ui.map.TvMapCanvas
import com.android.app.tvmap.ui.map.TvStreetViewOverlay
import com.android.app.tvmap.ui.theme.GoogleBlue
import com.android.app.tvmap.ui.theme.GoogleGreen
import com.android.app.tvmap.ui.theme.GoogleRed
import com.android.app.tvmap.ui.theme.GoogleYellow
import com.android.app.tvmap.ui.theme.TvAccentFocus
import com.android.app.tvmap.ui.theme.TvBackground
import com.android.app.tvmap.ui.theme.TvSurface
import com.android.app.tvmap.ui.theme.TvSurfaceVariant
import com.android.app.tvmap.ui.theme.TvTextPrimary
import com.android.app.tvmap.ui.theme.TvTextSecondary
import com.android.app.tvmap.viewmodel.TvMapViewModel

@Composable
fun TvMapScreen(
    viewModel: TvMapViewModel,
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    val uiState by viewModel.uiState.collectAsStateWithLifecycle()
    val mapFocusRequester = remember { FocusRequester() }
    var isSidebarVisible by remember { mutableStateOf(true) }

    val locationPermissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestMultiplePermissions()
    ) { _ ->
        viewModel.detectAndShowTvLocation(context)
    }

    LaunchedEffect(Unit) {
        viewModel.toastEvents.collect { message ->
            Toast.makeText(context, message, Toast.LENGTH_LONG).show()
        }
    }

    BackHandler {
        when {
            uiState.streetView.isActive -> viewModel.exitStreetView()
            uiState.isDetailsOpen -> viewModel.setDetailsOpen(false)
            uiState.isLayersMenuOpen -> viewModel.setLayersMenuOpen(false)
            uiState.isRoutePlannerOpen -> viewModel.setRoutePlannerOpen(false)
            uiState.activeRoute != null -> viewModel.clearActiveRoute()
            uiState.interactionMode == TvInteractionMode.MAP_PAN -> viewModel.setInteractionMode(TvInteractionMode.MENU_FOCUS)
        }
    }

    Box(
        modifier = modifier
            .fillMaxSize()
            .background(TvBackground)
            .testTag("tv_map_screen")
            .focusRequester(mapFocusRequester)
            .focusable()
            .onPreviewKeyEvent { event ->
                if (!uiState.streetView.isActive) return@onPreviewKeyEvent false
                val native = event.nativeKeyEvent
                val keyCode = native.keyCode

                if (native.action == KeyEvent.ACTION_DOWN) {
                    when (keyCode) {
                        KeyEvent.KEYCODE_DPAD_UP -> {
                            viewModel.setStreetViewForwardHeld(true)
                            return@onPreviewKeyEvent true
                        }
                        KeyEvent.KEYCODE_DPAD_DOWN -> {
                            viewModel.setStreetViewBackwardHeld(true)
                            return@onPreviewKeyEvent true
                        }
                        KeyEvent.KEYCODE_DPAD_LEFT -> {
                            viewModel.setStreetViewTurnLeftHeld(true)
                            return@onPreviewKeyEvent true
                        }
                        KeyEvent.KEYCODE_DPAD_RIGHT -> {
                            viewModel.setStreetViewTurnRightHeld(true)
                            return@onPreviewKeyEvent true
                        }
                        KeyEvent.KEYCODE_DPAD_CENTER, KeyEvent.KEYCODE_ENTER, KeyEvent.KEYCODE_MEDIA_PLAY_PAUSE -> {
                            if (native.repeatCount == 0) {
                                viewModel.toggleStreetViewPause()
                            }
                            return@onPreviewKeyEvent true
                        }
                        KeyEvent.KEYCODE_BACK -> {
                            viewModel.exitStreetView()
                            return@onPreviewKeyEvent true
                        }
                    }
                } else if (native.action == KeyEvent.ACTION_UP) {
                    when (keyCode) {
                        KeyEvent.KEYCODE_DPAD_UP -> {
                            viewModel.setStreetViewForwardHeld(false)
                            return@onPreviewKeyEvent true
                        }
                        KeyEvent.KEYCODE_DPAD_DOWN -> {
                            viewModel.setStreetViewBackwardHeld(false)
                            return@onPreviewKeyEvent true
                        }
                        KeyEvent.KEYCODE_DPAD_LEFT -> {
                            viewModel.setStreetViewTurnLeftHeld(false)
                            return@onPreviewKeyEvent true
                        }
                        KeyEvent.KEYCODE_DPAD_RIGHT -> {
                            viewModel.setStreetViewTurnRightHeld(false)
                            return@onPreviewKeyEvent true
                        }
                    }
                }
                false
            }
            .onKeyEvent { event ->
                if (event.nativeKeyEvent.action == KeyEvent.ACTION_DOWN) {
                    val keyCode = event.nativeKeyEvent.keyCode

                    if (keyCode == KeyEvent.KEYCODE_PAGE_UP || keyCode == KeyEvent.KEYCODE_MEDIA_FAST_FORWARD) {
                        viewModel.zoomIn()
                        return@onKeyEvent true
                    }
                    if (keyCode == KeyEvent.KEYCODE_PAGE_DOWN || keyCode == KeyEvent.KEYCODE_MEDIA_REWIND) {
                        viewModel.zoomOut()
                        return@onKeyEvent true
                    }

                    if (uiState.interactionMode == TvInteractionMode.MAP_PAN) {
                        when (keyCode) {
                            KeyEvent.KEYCODE_DPAD_UP -> {
                                viewModel.panBy(0f, -0.6f)
                                return@onKeyEvent true
                            }
                            KeyEvent.KEYCODE_DPAD_DOWN -> {
                                viewModel.panBy(0f, 0.6f)
                                return@onKeyEvent true
                            }
                            KeyEvent.KEYCODE_DPAD_LEFT -> {
                                viewModel.panBy(-0.6f, 0f)
                                return@onKeyEvent true
                            }
                            KeyEvent.KEYCODE_DPAD_RIGHT -> {
                                viewModel.panBy(0.6f, 0f)
                                return@onKeyEvent true
                            }
                            KeyEvent.KEYCODE_DPAD_CENTER, KeyEvent.KEYCODE_ENTER -> {
                                if (uiState.selectedLocation != null) {
                                    viewModel.setDetailsOpen(true)
                                } else {
                                    viewModel.toggleInteractionMode()
                                }
                                return@onKeyEvent true
                            }
                            KeyEvent.KEYCODE_BACK -> {
                                viewModel.setInteractionMode(TvInteractionMode.MENU_FOCUS)
                                return@onKeyEvent true
                            }
                        }
                    }
                }
                false
            }
    ) {
        // 1. Map Canvas Viewport (Background)
        TvMapCanvas(
            latitude = uiState.latitude,
            longitude = uiState.longitude,
            zoom = uiState.zoom,
            layer = uiState.activeLayer,
            overlays = uiState.activeOverlays,
            locations = uiState.allLocations,
            selectedLocation = uiState.selectedLocation,
            activeRoute = uiState.activeRoute,
            onPan = { dx, dy -> viewModel.panBy(dx, dy) },
            onSelectLocation = { loc -> viewModel.flyToLocation(loc) }
        )

        // 2. Top TV Navigation & Command Bar
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .background(
                    Brush.verticalGradient(
                        colors = listOf(
                            TvBackground.copy(alpha = 0.98f),
                            TvBackground.copy(alpha = 0.88f),
                            Color.Transparent
                        )
                    )
                )
                .padding(horizontal = 24.dp, vertical = 10.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Surface(
                        shape = CircleShape,
                        color = GoogleBlue,
                        modifier = Modifier.size(36.dp)
                    ) {
                        Box(contentAlignment = Alignment.Center) {
                            Icon(
                                Icons.Default.Tv,
                                contentDescription = "TV",
                                tint = Color.White,
                                modifier = Modifier.size(20.dp)
                            )
                        }
                    }

                    Spacer(modifier = Modifier.width(10.dp))

                    Column {
                        Text(
                            text = "TV Google Map",
                            color = TvTextPrimary,
                            fontSize = 18.sp,
                            fontWeight = FontWeight.Black
                        )
                        Text(
                            text = "Satellite • Street View • Smart Location Finder",
                            color = TvTextSecondary,
                            fontSize = 11.sp
                        )
                    }
                }

                LazyRow(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    item {
                        TvFocusButton(
                            text = "Satellite",
                            icon = Icons.Default.SatelliteAlt,
                            onClick = {
                                val next = if (uiState.activeLayer == MapLayerType.SATELLITE) {
                                    MapLayerType.STANDARD
                                } else {
                                    MapLayerType.SATELLITE
                                }
                                viewModel.setLayer(next)
                            },
                            isSelected = (uiState.activeLayer == MapLayerType.SATELLITE),
                            accentColor = GoogleGreen,
                            testTag = "quick_satellite_btn"
                        )
                    }
                    item {
                        TvFocusButton(
                            text = "Street View",
                            icon = Icons.Default.Streetview,
                            onClick = { viewModel.enterStreetView(uiState.selectedLocation) },
                            isSelected = uiState.streetView.isActive,
                            accentColor = GoogleYellow,
                            testTag = "enter_street_view_btn"
                        )
                    }
                    item {
                        TvFocusButton(
                            text = if (uiState.interactionMode == TvInteractionMode.MAP_PAN) "Exit Pan" else "Pan Map",
                            icon = Icons.Default.Public,
                            onClick = { viewModel.toggleInteractionMode() },
                            isSelected = (uiState.interactionMode == TvInteractionMode.MAP_PAN),
                            accentColor = GoogleYellow,
                            testTag = "toggle_pan_mode_btn"
                        )
                    }
                    item {
                        TvFocusButton(
                            text = "Layers",
                            icon = Icons.Default.Layers,
                            onClick = { viewModel.setLayersMenuOpen(true) },
                            isSelected = uiState.isLayersMenuOpen,
                            accentColor = GoogleBlue,
                            testTag = "layers_menu_btn"
                        )
                    }
                    item {
                        TvFocusButton(
                            text = "Route",
                            icon = Icons.Default.Directions,
                            onClick = { viewModel.setRoutePlannerOpen(true) },
                            isSelected = uiState.isRoutePlannerOpen || uiState.activeRoute != null,
                            accentColor = GoogleGreen,
                            testTag = "route_planner_btn"
                        )
                    }
                    item {
                        TvFocusButton(
                            text = "World",
                            onClick = { viewModel.resetToWorldView() },
                            testTag = "world_view_btn"
                        )
                    }
                    item {
                        TvFocusButton(
                            text = if (isSidebarVisible) "Hide List" else "Show List",
                            onClick = { isSidebarVisible = !isSidebarVisible },
                            testTag = "toggle_sidebar_btn"
                        )
                    }
                }
            }

            Spacer(modifier = Modifier.height(8.dp))

            // Row 2: Search Box + Quick Search Options
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically
            ) {
                TvAutoKeyboardSearchBox(
                    query = uiState.searchQuery,
                    onQueryChange = { viewModel.setSearchQuery(it) },
                    onSearchSubmit = { viewModel.submitSearchQuery() },
                    modifier = Modifier.width(310.dp)
                )

                if (uiState.isSearchingOnline) {
                    Spacer(modifier = Modifier.width(8.dp))
                    CircularProgressIndicator(
                        color = GoogleBlue,
                        strokeWidth = 2.dp,
                        modifier = Modifier.size(18.dp)
                    )
                }

                Spacer(modifier = Modifier.width(12.dp))

                LazyRow(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    contentPadding = PaddingValues(horizontal = 2.dp),
                    modifier = Modifier.weight(1f)
                ) {
                    item {
                        TvQuickSearchOptionPill(
                            label = "Restaurants",
                            icon = Icons.Default.Restaurant,
                            accentColor = GoogleRed,
                            onClick = { viewModel.quickSearchCategory(LocationCategory.RESTAURANTS, "Restaurant") },
                            testTag = "quick_search_restaurants"
                        )
                    }
                    item {
                        TvQuickSearchOptionPill(
                            label = "Coffee",
                            icon = Icons.Default.LocalCafe,
                            accentColor = GoogleYellow,
                            onClick = { viewModel.quickSearchCategory(LocationCategory.COFFEE, "Coffee") },
                            testTag = "quick_search_coffee"
                        )
                    }
                    item {
                        TvQuickSearchOptionPill(
                            label = "Shops",
                            icon = Icons.Default.ShoppingBag,
                            accentColor = GoogleGreen,
                            onClick = { viewModel.quickSearchCategory(LocationCategory.SHOPS, "Shop") },
                            testTag = "quick_search_shops"
                        )
                    }
                    item {
                        TvQuickSearchOptionPill(
                            label = "Supermarkets",
                            icon = Icons.Default.ShoppingCart,
                            accentColor = GoogleBlue,
                            onClick = { viewModel.quickSearchCategory(LocationCategory.SUPERMARKETS, "Supermarket") },
                            testTag = "quick_search_supermarkets"
                        )
                    }
                    item {
                        TvQuickSearchOptionPill(
                            label = "Showrooms",
                            icon = Icons.Default.DirectionsCar,
                            accentColor = TvAccentFocus,
                            onClick = { viewModel.quickSearchCategory(LocationCategory.SHOWROOMS, "Showroom") },
                            testTag = "quick_search_showrooms"
                        )
                    }
                }
            }

            Spacer(modifier = Modifier.height(8.dp))

            // Row 3: Smart Discovery Filters (Nearby, Favorites, Recent Searches, Categories)
            LazyRow(
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                contentPadding = PaddingValues(horizontal = 2.dp)
            ) {
                item {
                    TvFocusButton(
                        text = "Nearby First",
                        icon = Icons.Default.NearMe,
                        onClick = { viewModel.toggleSortByDistance() },
                        isSelected = uiState.sortByDistance,
                        accentColor = GoogleGreen,
                        testTag = "nearby_sort_btn"
                    )
                }
                item {
                    TvFocusButton(
                        text = "Saved (${uiState.favoriteIds.size})",
                        icon = Icons.Default.Star,
                        onClick = { viewModel.toggleShowFavoritesOnly() },
                        isSelected = uiState.showFavoritesOnly,
                        accentColor = GoogleYellow,
                        testTag = "favorites_filter_btn"
                    )
                }
                if (uiState.searchQuery.isEmpty()) {
                    items(uiState.recentSearches.take(3)) { recent ->
                        TvFocusButton(
                            text = recent,
                            icon = Icons.Default.History,
                            onClick = { viewModel.setSearchQuery(recent) },
                            accentColor = TvAccentFocus,
                            testTag = "recent_search_$recent"
                        )
                    }
                }
                items(LocationCategory.values()) { category ->
                    TvFocusButton(
                        text = category.label,
                        onClick = { viewModel.selectCategory(category) },
                        isSelected = (uiState.selectedCategory == category && uiState.searchQuery.isEmpty() && !uiState.showFavoritesOnly),
                        accentColor = GoogleBlue,
                        testTag = "category_chip_${category.name}"
                    )
                }
            }
        }

        // 3. Collapsible Left Destination Sidebar
        AnimatedVisibility(
            visible = isSidebarVisible && !uiState.streetView.isActive,
            enter = fadeIn(),
            exit = fadeOut(),
            modifier = Modifier
                .align(Alignment.CenterStart)
                .padding(start = 24.dp, top = 175.dp, bottom = 80.dp)
        ) {
            Surface(
                shape = RoundedCornerShape(18.dp),
                color = TvSurface.copy(alpha = 0.94f),
                border = BorderStroke(1.dp, TvSurfaceVariant),
                modifier = Modifier
                    .width(325.dp)
                    .fillMaxHeight()
                    .testTag("tv_destination_sidebar")
            ) {
                Column(modifier = Modifier.padding(14.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = when {
                                uiState.showFavoritesOnly -> "SAVED PLACES (${uiState.filteredLocations.size})"
                                uiState.searchQuery.isNotEmpty() -> "SEARCH RESULTS (${uiState.filteredLocations.size})"
                                else -> "EXPLORE PLACES (${uiState.filteredLocations.size})"
                            },
                            color = GoogleBlue,
                            fontSize = 11.sp,
                            fontWeight = FontWeight.Bold,
                            letterSpacing = 1.sp
                        )
                    }

                    Spacer(modifier = Modifier.height(8.dp))

                    LazyColumn(
                        verticalArrangement = Arrangement.spacedBy(8.dp),
                        modifier = Modifier.weight(1f)
                    ) {
                        items(uiState.filteredLocations, key = { it.id }) { location ->
                            val distKm = MapDataRepository.distanceKmBetween(
                                uiState.latitude,
                                uiState.longitude,
                                location.latitude,
                                location.longitude
                            )
                            TvLocationCard(
                                location = location,
                                isSelected = (uiState.selectedLocation?.id == location.id),
                                isFavorite = uiState.favoriteIds.contains(location.id),
                                distanceKm = distKm,
                                onClick = { viewModel.flyToLocation(location) }
                            )
                        }
                    }

                    if (uiState.selectedLocation != null) {
                        Spacer(modifier = Modifier.height(10.dp))
                        Row(
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            TvFocusButton(
                                text = "Details",
                                icon = Icons.Default.Info,
                                onClick = { viewModel.setDetailsOpen(true) },
                                isSelected = true,
                                accentColor = GoogleBlue,
                                modifier = Modifier.weight(1f),
                                testTag = "inspect_place_btn"
                            )
                            TvFocusButton(
                                text = "Walk Street",
                                icon = Icons.Default.Streetview,
                                onClick = { viewModel.enterStreetView(uiState.selectedLocation) },
                                isSelected = true,
                                accentColor = GoogleYellow,
                                modifier = Modifier.weight(1f),
                                testTag = "sidebar_street_view_btn"
                            )
                        }
                    }
                }
            }
        }

        // 4. On-Screen D-Pad (Bottom Left)
        if (!uiState.streetView.isActive) {
            OnScreenDpad(
                onPan = { dx, dy -> viewModel.panBy(dx * 0.5f, dy * 0.5f) },
                onCenterClick = {
                    if (uiState.selectedLocation != null) {
                        viewModel.setDetailsOpen(true)
                    } else {
                        viewModel.toggleInteractionMode()
                    }
                },
                onZoomIn = { viewModel.zoomIn() },
                onZoomOut = { viewModel.zoomOut() },
                modifier = Modifier
                    .align(Alignment.BottomStart)
                    .padding(start = 24.dp, bottom = 16.dp)
            )
        }

        // 5. Bottom Center: Current Location & Mode Badge
        if (!uiState.streetView.isActive) {
            Column(
                horizontalAlignment = Alignment.CenterHorizontally,
                modifier = Modifier
                    .align(Alignment.BottomCenter)
                    .padding(bottom = 16.dp)
            ) {
                TvCurrentLocationBottomBar(
                    onClick = {
                        val hasFine = ContextCompat.checkSelfPermission(
                            context,
                            Manifest.permission.ACCESS_FINE_LOCATION
                        ) == PackageManager.PERMISSION_GRANTED
                        val hasCoarse = ContextCompat.checkSelfPermission(
                            context,
                            Manifest.permission.ACCESS_COARSE_LOCATION
                        ) == PackageManager.PERMISSION_GRANTED

                        if (!hasFine && !hasCoarse) {
                            locationPermissionLauncher.launch(
                                arrayOf(
                                    Manifest.permission.ACCESS_FINE_LOCATION,
                                    Manifest.permission.ACCESS_COARSE_LOCATION
                                )
                            )
                        } else {
                            viewModel.detectAndShowTvLocation(context)
                        }
                    }
                )

                Spacer(modifier = Modifier.height(8.dp))

                TvRemoteControlGuide(
                    currentMode = uiState.interactionMode,
                    onToggleMode = { viewModel.toggleInteractionMode() }
                )
            }
        }

        // 6. Floating Zoom In/Out Buttons (Right Center)
        if (!uiState.streetView.isActive) {
            Surface(
                shape = RoundedCornerShape(14.dp),
                color = TvSurface.copy(alpha = 0.92f),
                border = BorderStroke(1.dp, TvSurfaceVariant),
                modifier = Modifier
                    .align(Alignment.CenterEnd)
                    .padding(end = 24.dp)
            ) {
                Column(modifier = Modifier.padding(6.dp)) {
                    TvFocusButton(
                        text = "+",
                        onClick = { viewModel.zoomIn() },
                        accentColor = GoogleBlue,
                        testTag = "zoom_in_btn",
                        modifier = Modifier.size(44.dp)
                    )
                    Spacer(modifier = Modifier.height(6.dp))
                    TvFocusButton(
                        text = "-",
                        onClick = { viewModel.zoomOut() },
                        accentColor = GoogleBlue,
                        testTag = "zoom_out_btn",
                        modifier = Modifier.size(44.dp)
                    )
                }
            }
        }

        // 7. Modals
        if (uiState.isDetailsOpen && uiState.selectedLocation != null) {
            val selected = uiState.selectedLocation!!
            TvLocationDetailDialog(
                location = selected,
                isFavorite = uiState.favoriteIds.contains(selected.id),
                onToggleFavorite = { viewModel.toggleFavorite(selected.id) },
                onClose = { viewModel.setDetailsOpen(false) },
                onFlyTo = {
                    viewModel.flyToLocation(selected)
                    viewModel.setDetailsOpen(false)
                },
                onEnterStreetView = {
                    viewModel.enterStreetView(selected)
                }
            )
        }

        if (uiState.isLayersMenuOpen) {
            TvLayersDialog(
                currentLayer = uiState.activeLayer,
                activeOverlays = uiState.activeOverlays,
                onSelectLayer = { viewModel.setLayer(it) },
                onToggleOverlay = { viewModel.toggleOverlay(it) },
                onClose = { viewModel.setLayersMenuOpen(false) }
            )
        }

        if (uiState.isRoutePlannerOpen) {
            TvRoutePlannerDialog(
                origin = uiState.routeOrigin,
                destination = uiState.routeDestination,
                allLocations = uiState.allLocations,
                onSelectOrigin = { viewModel.setRouteOrigin(it) },
                onSelectDestination = { viewModel.setRouteDestination(it) },
                onCalculate = { viewModel.calculateRouteBetweenPoints() },
                onClose = { viewModel.setRoutePlannerOpen(false) }
            )
        }

        // 8. Fullscreen Interactive 3D TV Street View Mode
        if (uiState.streetView.isActive) {
            TvStreetViewOverlay(
                streetView = uiState.streetView,
                nearbyLocations = uiState.allLocations.take(6),
                isForwardActive = viewModel.isHoldingForward,
                isBackwardActive = viewModel.isHoldingBackward,
                isLeftActive = viewModel.isHoldingTurnLeft,
                isRightActive = viewModel.isHoldingTurnRight,
                onStepFrame = { dt -> viewModel.stepStreetViewFrame(dt) },
                onHoldForward = { held -> viewModel.setStreetViewForwardHeld(held) },
                onHoldBackward = { held -> viewModel.setStreetViewBackwardHeld(held) },
                onHoldTurnLeft = { held -> viewModel.setStreetViewTurnLeftHeld(held) },
                onHoldTurnRight = { held -> viewModel.setStreetViewTurnRightHeld(held) },
                onTogglePause = { viewModel.toggleStreetViewPause() },
                onCycleTimeOfDay = { viewModel.cycleStreetViewTimeOfDay() },
                onExit = { viewModel.exitStreetView() }
            )
        }
    }
}
