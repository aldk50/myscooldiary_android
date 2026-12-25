package by.myscooldiary.app

import android.os.Bundle
import android.os.SystemClock
import android.widget.Toast
import androidx.activity.ComponentActivity
import androidx.activity.compose.BackHandler
import androidx.activity.compose.setContent
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.platform.LocalContext
import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import by.myscooldiary.app.ui.AppViewModel
import by.myscooldiary.app.ui.MyScoolDiaryApp

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        val container = (applicationContext as MyScoolDiaryApplication).container
        setContent {
            val context = LocalContext.current
            var lastBackPress by remember { mutableLongStateOf(0L) }
            BackHandler {
                val now = SystemClock.elapsedRealtime()
                if (now - lastBackPress < 2_000L) {
                    finish()
                } else {
                    lastBackPress = now
                    Toast.makeText(context, R.string.press_back_again, Toast.LENGTH_SHORT).show()
                }
            }

            val factory = object : ViewModelProvider.Factory {
                @Suppress("UNCHECKED_CAST")
                override fun <T : ViewModel> create(modelClass: Class<T>): T =
                    AppViewModel(
                        container.repository,
                        container.settings,
                        container.updateChecker,
                        container.updateStore,
                        container.updateInstaller,
                        container.electivesStore,
                    ) as T
            }
            val viewModel: AppViewModel = ViewModelProvider(this, factory)[AppViewModel::class.java]
            MyScoolDiaryApp(viewModel)
        }
    }
}
