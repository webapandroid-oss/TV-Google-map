package com.android.app.tvmap

import android.os.Bundle
import android.view.KeyEvent
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.viewModels
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.material3.Surface
import androidx.compose.ui.Modifier
import com.android.app.tvmap.model.TvInteractionMode
import com.android.app.tvmap.ui.screens.TvMapScreen
import com.android.app.tvmap.ui.theme.TvBackground
import com.android.app.tvmap.ui.theme.TvGoogleMapTheme
import com.android.app.tvmap.viewmodel.TvMapViewModel

class MainActivity : ComponentActivity() {

    private val viewModel: TvMapViewModel by viewModels()

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()

        setContent {
            TvGoogleMapTheme {
                Surface(
                    modifier = Modifier.fillMaxSize(),
                    color = TvBackground
                ) {
                    TvMapScreen(viewModel = viewModel)
                }
            }
        }
    }

    override fun onKeyDown(keyCode: Int, event: KeyEvent?): Boolean {
        val state = viewModel.uiState.value

        if (state.streetView.isActive) {
            when (keyCode) {
                KeyEvent.KEYCODE_DPAD_UP -> {
                    viewModel.setStreetViewForwardHeld(true)
                    return true
                }
                KeyEvent.KEYCODE_DPAD_DOWN -> {
                    viewModel.setStreetViewBackwardHeld(true)
                    return true
                }
                KeyEvent.KEYCODE_DPAD_LEFT -> {
                    viewModel.setStreetViewTurnLeftHeld(true)
                    return true
                }
                KeyEvent.KEYCODE_DPAD_RIGHT -> {
                    viewModel.setStreetViewTurnRightHeld(true)
                    return true
                }
                KeyEvent.KEYCODE_DPAD_CENTER, KeyEvent.KEYCODE_ENTER, KeyEvent.KEYCODE_MEDIA_PLAY_PAUSE -> {
                    if (event?.repeatCount == 0) {
                        viewModel.toggleStreetViewPause()
                    }
                    return true
                }
                KeyEvent.KEYCODE_BACK -> {
                    viewModel.exitStreetView()
                    return true
                }
            }
        }

        when (keyCode) {
            KeyEvent.KEYCODE_PAGE_UP, KeyEvent.KEYCODE_MEDIA_FAST_FORWARD -> {
                viewModel.zoomIn()
                return true
            }
            KeyEvent.KEYCODE_PAGE_DOWN, KeyEvent.KEYCODE_MEDIA_REWIND -> {
                viewModel.zoomOut()
                return true
            }
            KeyEvent.KEYCODE_DPAD_UP -> {
                if (state.interactionMode == TvInteractionMode.MAP_PAN) {
                    viewModel.panBy(0f, -0.6f)
                    return true
                }
            }
            KeyEvent.KEYCODE_DPAD_DOWN -> {
                if (state.interactionMode == TvInteractionMode.MAP_PAN) {
                    viewModel.panBy(0f, 0.6f)
                    return true
                }
            }
            KeyEvent.KEYCODE_DPAD_LEFT -> {
                if (state.interactionMode == TvInteractionMode.MAP_PAN) {
                    viewModel.panBy(-0.6f, 0f)
                    return true
                }
            }
            KeyEvent.KEYCODE_DPAD_RIGHT -> {
                if (state.interactionMode == TvInteractionMode.MAP_PAN) {
                    viewModel.panBy(0.6f, 0f)
                    return true
                }
            }
            KeyEvent.KEYCODE_DPAD_CENTER, KeyEvent.KEYCODE_ENTER -> {
                if (state.interactionMode == TvInteractionMode.MAP_PAN) {
                    if (state.selectedLocation != null) {
                        viewModel.setDetailsOpen(true)
                    } else {
                        viewModel.toggleInteractionMode()
                    }
                    return true
                }
            }
        }

        return super.onKeyDown(keyCode, event)
    }

    override fun onKeyUp(keyCode: Int, event: KeyEvent?): Boolean {
        val state = viewModel.uiState.value
        if (state.streetView.isActive) {
            when (keyCode) {
                KeyEvent.KEYCODE_DPAD_UP -> {
                    viewModel.setStreetViewForwardHeld(false)
                    return true
                }
                KeyEvent.KEYCODE_DPAD_DOWN -> {
                    viewModel.setStreetViewBackwardHeld(false)
                    return true
                }
                KeyEvent.KEYCODE_DPAD_LEFT -> {
                    viewModel.setStreetViewTurnLeftHeld(false)
                    return true
                }
                KeyEvent.KEYCODE_DPAD_RIGHT -> {
                    viewModel.setStreetViewTurnRightHeld(false)
                    return true
                }
            }
        }
        return super.onKeyUp(keyCode, event)
    }
}
