package tw.motu.app

import android.content.Intent
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.viewModels
import androidx.core.view.WindowCompat
import tw.motu.app.data.IncomingIntentParser
import tw.motu.app.data.IncomingFileRequest
import tw.motu.app.navigation.MoTuNavHost
import tw.motu.app.ui.theme.MoTuTheme

class MainActivity : ComponentActivity() {
    private val container: AppContainer
        get() = (application as MoTuApplication).container

    private val mainViewModel: MainViewModel by viewModels {
        MainViewModel.factory(container.fileRepository, container.settingsRepository)
    }

    private val intentParser = IncomingIntentParser()

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        WindowCompat.setDecorFitsSystemWindows(window, true)
        if (savedInstanceState == null) {
            handleIncomingIntent(intent)
        }
        setContent {
            MoTuTheme {
                MoTuNavHost(
                    viewModel = mainViewModel,
                    onOpenFile = { uri, flags ->
                        mainViewModel.open(
                            IncomingFileRequest(
                                uri = uri,
                                source = tw.motu.app.data.OpenSource.SAF,
                                grantFlags = flags,
                            ),
                        )
                    },
                )
            }
        }
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        setIntent(intent)
        handleIncomingIntent(intent)
    }

    private fun handleIncomingIntent(intent: Intent?) {
        intentParser.parse(intent)?.let(mainViewModel::open)
    }
}
