package com.news360.app

import android.content.Intent
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.core.splashscreen.SplashScreen.Companion.installSplashScreen
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.lifecycleScope
import com.news360.app.data.prefs.PreferencesRepository
import com.news360.app.data.prefs.UserPreference
import com.news360.app.ui.AppNav
import com.news360.app.ui.theme.News360Theme
import dagger.hilt.android.AndroidEntryPoint
import javax.inject.Inject
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch

@AndroidEntryPoint
class MainActivity : ComponentActivity() {
    @Inject lateinit var prefs: PreferencesRepository

    private var pendingArticle by mutableStateOf<String?>(null)
    @Volatile private var ready = false

    override fun onCreate(savedInstanceState: Bundle?) {
        val splash = installSplashScreen()
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        // Hold the splash until preferences (theme!) are loaded to avoid a light/dark flash.
        splash.setKeepOnScreenCondition { !ready }
        lifecycleScope.launch {
            prefs.flow.first()
            ready = true
        }
        pendingArticle = intent?.getStringExtra(EXTRA_ARTICLE_ID)
        setContent {
            val p by prefs.flow.collectAsStateWithLifecycle(initialValue = UserPreference())
            News360Theme(themeMode = p.theme, fontScale = p.fontScale) {
                AppNav(pendingArticleId = pendingArticle, onPendingConsumed = { pendingArticle = null })
            }
        }
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        setIntent(intent)
        pendingArticle = intent.getStringExtra(EXTRA_ARTICLE_ID)
    }

    companion object {
        const val EXTRA_ARTICLE_ID = "article_id"
    }
}
