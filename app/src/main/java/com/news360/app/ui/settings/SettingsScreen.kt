package com.news360.app.ui.settings

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowRight
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Slider
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.news360.app.BuildConfig
import com.news360.app.core.formatDateTime
import com.news360.app.data.catalog.Languages
import com.news360.app.data.prefs.Keys
import com.news360.app.ui.components.NewsTopBar

@Composable
fun SettingsScreen(
    onSearch: () -> Unit,
    onSources: () -> Unit,
    onCategories: () -> Unit,
    onPersonalise: () -> Unit,
    vm: SettingsViewModel = hiltViewModel(),
) {
    val p by vm.prefs.collectAsStateWithLifecycle()
    val toast by vm.toast.collectAsStateWithLifecycle()
    val snackbar = remember { SnackbarHostState() }
    LaunchedEffect(toast) {
        toast?.let {
            snackbar.showSnackbar(it)
            vm.consumeToast()
        }
    }
    var confirmDelete by remember { mutableStateOf(false) }
    var aiUrl by remember(p.aiBaseUrl) { mutableStateOf(p.aiBaseUrl) }
    var aiModel by remember(p.aiModel) { mutableStateOf(p.aiModel) }
    var aiKey by remember { mutableStateOf("") }

    Scaffold(
        topBar = { NewsTopBar("Settings", onSearch) },
        snackbarHost = { SnackbarHost(snackbar) },
        contentWindowInsets = WindowInsets(0, 0, 0, 0),
    ) { pad ->
        Box2(Modifier.padding(pad)) {
            Column(
                Modifier.widthIn(max = 720.dp).fillMaxSize().verticalScroll(rememberScrollState()).padding(horizontal = 16.dp, vertical = 8.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                SectionTitle("Content")
                NavRow("News sources", "Connection status, feed URLs, enable / disable", onSources)
                NavRow("Categories", "Choose which categories appear in your feed", onCategories)
                NavRow("Personalisation", "Countries, publications, languages, excluded topics, breaking news, sorting", onPersonalise)

                SectionTitle("Appearance")
                ChoiceRow("Theme", listOf("system" to "System", "light" to "Light", "dark" to "Dark"), p.theme, { vm.set(Keys.THEME, it) })
                Column {
                    Text("Font size  (${(p.fontScale * 100).toInt()}%)")
                    Slider(value = p.fontScale, onValueChange = { vm.set(Keys.FONT_SCALE, it) }, valueRange = 0.85f..1.4f)
                }
                SwitchRow("Show images on cards", "Turn off to save data and memory", p.showImages) { vm.set(Keys.SHOW_IMAGES, it) }
                Column {
                    Text("Swipe sensitivity")
                    Text("Higher = a shorter swipe changes the card", fontSize = 12.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    Slider(value = p.swipeSensitivity, onValueChange = { vm.set(Keys.SWIPE, it) })
                }

                SectionTitle("Language")
                ChoiceRow(
                    "Default language", Languages.supported.map { it.code to it.name }, p.defaultLanguage,
                    { vm.set(Keys.DEFAULT_LANG, it) },
                    hint = "Headlines can be translated to this language from the article screen. More Indian languages can be enabled in the source catalogue.",
                )

                SectionTitle("Refresh & data")
                ChoiceRow("Auto-refresh interval", INTERVAL_OPTIONS, p.refreshIntervalMin, { vm.set(Keys.REFRESH_MIN, it) },
                    hint = "Android decides the exact moment to save battery; the minimum is 15 minutes.")
                SwitchRow("Wi-Fi only", "No background refresh or downloads on mobile data", p.wifiOnly) { vm.set(Keys.WIFI_ONLY, it) }
                ChoiceRow(
                    "Mobile data usage", listOf("full" to "Full", "lite" to "Lite (no image downloads)"), p.mobileDataMode,
                    { vm.set(Keys.MOBILE_MODE, it) },
                )
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Column(Modifier.weight(1f)) {
                        Text("Last successful refresh")
                        Text(
                            if (p.lastRefreshAt > 0) formatDateTime(p.lastRefreshAt) else "Never",
                            fontSize = 12.sp, color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                    OutlinedButton(onClick = vm::refreshNow) { Text("Refresh now") }
                }

                SectionTitle("AI summaries")
                Text(
                    "NEWS360 works without AI (it shows the publisher's own excerpt). To get AI summaries and translation, enter any OpenAI-compatible endpoint. " +
                        "Your API key is stored encrypted on this device only. For a local model use an https URL, or http://localhost / http://10.0.2.2 (adb reverse / emulator).",
                    fontSize = 12.sp, color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                OutlinedTextField(
                    aiUrl, { aiUrl = it }, label = { Text("Base URL (e.g. https://api.openai.com/v1)") }, singleLine = true,
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Uri), modifier = Modifier.fillMaxWidth(),
                )
                OutlinedTextField(aiModel, { aiModel = it }, label = { Text("Model name") }, singleLine = true, modifier = Modifier.fillMaxWidth())
                OutlinedTextField(
                    aiKey, { aiKey = it }, singleLine = true, modifier = Modifier.fillMaxWidth(),
                    label = { Text(if (vm.aiKeyStored) "API key (saved — type to replace)" else "API key") },
                    visualTransformation = PasswordVisualTransformation(),
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Password),
                    supportingText = { if (!vm.secureStorageAvailable) Text("Secure storage is unavailable on this device; the key cannot be saved.") },
                )
                Button(onClick = { vm.saveAi(aiUrl, aiModel, aiKey.ifBlank { null }); aiKey = "" }) { Text("Save AI settings") }

                SectionTitle("Offline storage")
                SwitchRow("Download bookmarked stories", "Bookmarking also saves the story for offline reading", p.autoDownloadBookmarks) {
                    vm.set(Keys.AUTO_DL_BOOKMARKS, it)
                }
                ChoiceRow(
                    "Auto-delete downloads older than", listOf(0 to "Never", 7 to "7 days", 15 to "15 days", 30 to "30 days"),
                    p.autoDeleteDays, { vm.set(Keys.AUTO_DELETE, it) }, hint = "Bookmarked stories are kept.",
                )
                OutlinedButton(onClick = { confirmDelete = true }) { Text("Delete all downloads") }

                HorizontalDivider()
                Text("NEWS360 ${BuildConfig.VERSION_NAME}", fontSize = 12.sp, color = MaterialTheme.colorScheme.outline)
                Text(
                    "Headlines, excerpts and images belong to their publishers. Summaries are generated from the publisher's own excerpt and never invent missing details.",
                    fontSize = 11.sp, color = MaterialTheme.colorScheme.outline,
                )
                Spacer(Modifier.height(24.dp))
            }
        }
    }
    if (confirmDelete) {
        AlertDialog(
            onDismissRequest = { confirmDelete = false },
            title = { Text("Delete all downloads?") },
            text = { Text("Offline copies and images will be removed from this device.") },
            confirmButton = { TextButton(onClick = { vm.deleteAllDownloads(); confirmDelete = false }) { Text("Delete") } },
            dismissButton = { TextButton(onClick = { confirmDelete = false }) { Text("Cancel") } },
        )
    }
}

@Composable
private fun Box2(modifier: Modifier, content: @Composable () -> Unit) {
    androidx.compose.foundation.layout.Box(modifier.fillMaxSize(), contentAlignment = Alignment.TopCenter) { content() }
}

@Composable
private fun NavRow(title: String, subtitle: String, onClick: () -> Unit) {
    Row(Modifier.fillMaxWidth().clickable(onClick = onClick).padding(vertical = 6.dp), verticalAlignment = Alignment.CenterVertically) {
        Column(Modifier.weight(1f)) {
            Text(title, style = MaterialTheme.typography.titleMedium)
            Text(subtitle, fontSize = 12.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
        Icon(Icons.AutoMirrored.Filled.KeyboardArrowRight, null)
    }
}
