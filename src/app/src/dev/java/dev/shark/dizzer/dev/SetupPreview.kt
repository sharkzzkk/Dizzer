package dev.shark.dizzer.dev

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import dev.shark.dizzer.ui.onboarding.BackendChoiceScreen
import dev.shark.dizzer.ui.theme.DizzerTheme

/**
 * The first screen of a new install, shown on its own without touching the
 * install's own choice: `adb shell am start -n dev.shark.dizzer/.dev.SetupPreview`.
 * Picking a service just closes it.
 */
class SetupPreview : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        setContent {
            DizzerTheme(darkTheme = true) {
                BackendChoiceScreen(onChoose = { finish() })
            }
        }
    }
}
