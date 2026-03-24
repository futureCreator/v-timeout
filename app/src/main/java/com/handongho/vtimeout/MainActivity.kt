package com.handongho.vtimeout

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.lifecycle.viewmodel.compose.viewModel
import com.handongho.vtimeout.ui.MainScreen
import com.handongho.vtimeout.ui.theme.VTimeoutTheme
import com.handongho.vtimeout.viewmodel.MainViewModel
import com.handongho.vtimeout.viewmodel.MainViewModelFactory

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()

        val app = application as VTimeoutApp
        val factory = MainViewModelFactory(app.database.scheduleDao())

        setContent {
            VTimeoutTheme {
                val viewModel: MainViewModel = viewModel(factory = factory)
                MainScreen(viewModel = viewModel)
            }
        }
    }
}
