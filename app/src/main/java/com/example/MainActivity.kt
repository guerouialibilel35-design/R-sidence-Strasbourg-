package com.example

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.lifecycle.viewmodel.compose.viewModel
import com.example.ui.SyndicApp
import com.example.ui.SyndicViewModel
import com.example.ui.theme.SyndicProTheme

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        setContent {
            SyndicProTheme {
                val vm: SyndicViewModel = viewModel()
                SyndicApp(viewModel = vm)
            }
        }
    }
}
