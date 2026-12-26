package com.example

import android.graphics.Color
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.SystemBarStyle
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.annotation.OptIn
import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.media3.common.util.UnstableApi
import com.example.ui.FrameRoot
import com.example.ui.theme.FrameTheme
import com.example.ui.viewmodel.FavoritesViewModel
import com.example.ui.viewmodel.HomeViewModel
import com.example.ui.viewmodel.LibraryViewModel
import com.example.ui.viewmodel.MainViewModel
import com.example.ui.viewmodel.SettingsViewModel

class MainActivity : ComponentActivity() {
    @OptIn(UnstableApi::class)
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge(
            statusBarStyle = SystemBarStyle.dark(Color.TRANSPARENT),
            navigationBarStyle = SystemBarStyle.dark(Color.TRANSPARENT),
        )

        val container = (application as FrameApp).container

        setContent {
            val mainViewModel: MainViewModel = viewModel(
                factory = simpleFactory {
                    MainViewModel(applicationContext, container.repository, container.playerManager)
                },
            )
            val homeViewModel: HomeViewModel = viewModel(
                factory = simpleFactory { HomeViewModel(container.repository) },
            )
            val libraryViewModel: LibraryViewModel = viewModel(
                factory = simpleFactory { LibraryViewModel(container.repository) },
            )
            val favoritesViewModel: FavoritesViewModel = viewModel(
                factory = simpleFactory { FavoritesViewModel(container.repository) },
            )
            val settingsViewModel: SettingsViewModel = viewModel(
                factory = simpleFactory { SettingsViewModel(container.repository) },
            )

            FrameTheme {
                FrameRoot(
                    container = container,
                    mainViewModel = mainViewModel,
                    homeViewModel = homeViewModel,
                    libraryViewModel = libraryViewModel,
                    favoritesViewModel = favoritesViewModel,
                    settingsViewModel = settingsViewModel,
                )
            }
        }
    }
}

private inline fun <reified VM : ViewModel> simpleFactory(
    crossinline creator: () -> VM,
): ViewModelProvider.Factory = object : ViewModelProvider.Factory {
    @Suppress("UNCHECKED_CAST")
    override fun <T : ViewModel> create(modelClass: Class<T>): T = creator() as T
}
