package com.curestream.mobile

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.compose.material3.windowsizeclass.ExperimentalMaterial3WindowSizeClassApi
import androidx.compose.material3.windowsizeclass.calculateWindowSizeClass
import androidx.compose.runtime.getValue
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.curestream.mobile.ui.CureStreamRoot
import com.curestream.mobile.ui.screens.ThemeViewModel
import com.curestream.mobile.ui.theme.CureStreamTheme
import dagger.hilt.android.AndroidEntryPoint

@AndroidEntryPoint
class MainActivity : ComponentActivity() {
    @OptIn(ExperimentalMaterial3WindowSizeClassApi::class)
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContent {
            val width = calculateWindowSizeClass(this).widthSizeClass
            val themeViewModel: ThemeViewModel = hiltViewModel()
            val preference by themeViewModel.preference.collectAsStateWithLifecycle()
            CureStreamTheme(preference) {
                CureStreamRoot(widthSizeClass = width)
            }
        }
    }
}
