package com.example.mintly

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.BackHandler
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.systemBarsPadding
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        val state = AppState(applicationContext)
        setContent {
            MaterialTheme(colorScheme = lightColorScheme(primary = DeepGreen, surface = Color.White, background = Color.White)) {
                App(state)
            }
        }
    }
}

@Composable
fun App(state: AppState) {
    val stack = remember { mutableStateListOf<Screen>(Screen.Home) }
    fun nav(sc: Screen) {
        if (sc is Screen.Home || sc is Screen.Spending) { stack.clear(); stack.add(sc) } else stack.add(sc)
    }
    fun back() { if (stack.size > 1) stack.removeAt(stack.lastIndex) }
    BackHandler(enabled = stack.size > 1) { back() }

    val top = stack.last()
    Box(Modifier.fillMaxSize().background(Color.White).systemBarsPadding()) {
        when (top) {
            is Screen.Home -> HomeScreen(state) { nav(it) }
            is Screen.Spending -> SpendingScreen(state) { nav(it) }
            is Screen.All -> AllScreen(state, { back() }) { nav(it) }
            is Screen.Add -> AddScreen(state) { back() }
            is Screen.Detail -> DetailScreen(state, top.id) { back() }
        }
        if (top is Screen.Home || top is Screen.Spending || top is Screen.All) {
            BottomBar(top, { nav(it) }, Modifier.align(Alignment.BottomCenter).padding(bottom = 12.dp))
        }
    }
}
