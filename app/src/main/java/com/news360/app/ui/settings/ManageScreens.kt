package com.news360.app.ui.settings

import android.Manifest
import android.os.Build
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Close
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Checkbox
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.InputChip
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.foundation.text.KeyboardOptions
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.news360.app.core.formatTime
import com.news360.app.data.catalog.Countries
import com.news360.app.data.catalog.Languages
import com.news360.app.data.local.SourceEntity
import com.news360.app.data.prefs.Keys
import com.news360.app.ui.components.SourceLogo

@Composable
private fun SubScreen(title: String, onBack: () -> Unit, snackbar: SnackbarHostState? = null, actions: @Composable androidx.compose.foundation.layout.RowScope.() -> Unit = {}, content: @Composable () -> Unit) {
    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text(title) },
                navigationIcon = { IconButton(onClick = onBack) { Icon(Icons.AutoMirrored.Filled.ArrowBack, "Back") } },
                actions = actions,
            )
        },
        snackbarHost = { if (snackbar != null) SnackbarHost(snackbar) },
        contentWindowInsets = WindowInsets(0, 0, 0, 0),
    ) { pad -> Box(Modifier.padding(pad).fillMaxSize(), contentAlignment = Alignment.TopCenter) { content() } }
}

// ---------------------------------------------------------------- Sources

@Composable
fun SourcesScreen(onBack: () -> Unit, vm: SettingsViewModel = hiltViewModel()) {
    val sources by vm.sources.collectAsStateWithLifecycle()
    val testing by vm.testing.collectAsStateWithLifecycle()
    val toast by vm.toast.collectAsStateWithLifecycle()
    val snackbar = remember { SnackbarHostState() }
    LaunchedEffect(toast) {
        toast?.let {
            snackbar.showSnackbar(it)
            vm.consumeToast()
        }
    }
    var editing by remember { mutableStateOf<SourceEntity?>(null) }
    var adding by remember { mutableStateOf(false) }

    SubScreen(
        "News sources", onBack, snackbar,
        actions = { IconButton(onClick = { adding = true }) { Icon(Icons.Filled.Add, "Add custom source") } },
    ) {
        LazyColumn(Modifier.widthIn(max = 720.dp).fillMaxSize(), contentPadding = PaddingValues(16.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
            item {
                Text(
                    "Tap a source to edit its feed URL or test the connection. Sources without a public feed are listed but stay off until you add an authorised feed URL.",
                    fontSize = 12.sp, color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
            var lastGroup = ""
            sources.forEach { s ->
                if (s.groupName != lastGroup) {
                    lastGroup = s.groupName
                    item(key = "h_${s.groupName}") {
                        Text(s.groupName, style = MaterialTheme.typography.titleMedium, color = MaterialTheme.colorScheme.primary, modifier = Modifier.padding(top = 14.dp, bottom = 4.dp))
                    }
                }
                item(key = s.id) {
                    SourceRow(s, testing == s.id, onToggle = { vm.setSourceEnabled(s.id, it) }, onClick = { editing = s })
                }
            }
        }
    }

    editing?.let { s ->
        EditSourceDialog(
            s, testing == s.id,
            onDismiss = { editing = null },
            onSave = { vm.saveSource(it); editing = null },
            onTest = { updated -> vm.saveAndTest(updated) },
            onDelete = { vm.deleteCustomSource(s.id); editing = null },
        )
    }
    if (adding) AddSourceDialog(onDismiss = { adding = false }, onAdd = { n, u, l -> vm.addCustomSource(n, u, l); adding = false })
}

@Composable
private fun SourceRow(s: SourceEntity, testing: Boolean, onToggle: (Boolean) -> Unit, onClick: () -> Unit) {
    val (status, isError) = when {
        testing -> "Testing connection…" to false
        s.feedUrl.isBlank() -> "No feed configured" to false
        s.lastError != null -> "Error: ${s.lastError}" to true
        s.lastSuccessAt != null -> "Connected · last refresh ${formatTime(s.lastSuccessAt)}" to false
        else -> "Not refreshed yet" to false
    }
    Row(Modifier.fillMaxWidth().clickable(onClick = onClick).padding(vertical = 8.dp), verticalAlignment = Alignment.CenterVertically) {
        SourceLogo(s, 36.dp)
        Spacer(Modifier.width(12.dp))
        Column(Modifier.weight(1f)) {
            Text(s.name, style = MaterialTheme.typography.titleMedium)
            Text(
                status, fontSize = 12.sp, maxLines = 2, overflow = TextOverflow.Ellipsis,
                color = if (isError) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
        Switch(checked = s.enabled, onCheckedChange = onToggle, enabled = s.feedUrl.isNotBlank())
    }
}

@Composable
private fun EditSourceDialog(
    s: SourceEntity, testing: Boolean, onDismiss: () -> Unit,
    onSave: (SourceEntity) -> Unit, onTest: (SourceEntity) -> Unit, onDelete: () -> Unit,
) {
    var url by remember(s.id) { mutableStateOf(s.feedUrl) }
    var cache by remember(s.id) { mutableStateOf(s.cacheImages) }
    fun draft() = s.copy(feedUrl = url.trim(), cacheImages = cache, enabled = if (url.isBlank()) false else (s.enabled || s.feedUrl.isBlank()))
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(s.name) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                s.note?.let { Text(it, fontSize = 12.sp, color = MaterialTheme.colorScheme.onSurfaceVariant) }
                OutlinedTextField(
                    url, { url = it }, label = { Text("Feed URL (https)") }, modifier = Modifier.fillMaxWidth(),
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Uri),
                )
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text("Allow offline image copies", Modifier.weight(1f), fontSize = 14.sp)
                    Switch(cache, { cache = it })
                }
                if (s.lastError != null) Text("Last error: ${s.lastError}", fontSize = 12.sp, color = MaterialTheme.colorScheme.error)
                OutlinedButton(onClick = { onTest(draft()) }, enabled = !testing && url.startsWith("https://")) {
                    Text(if (testing) "Testing…" else "Save & test connection")
                }
                if (s.custom) TextButton(onClick = onDelete) { Text("Delete this source", color = MaterialTheme.colorScheme.error) }
            }
        },
        confirmButton = { TextButton(onClick = { onSave(draft()) }) { Text("Save") } },
        dismissButton = { TextButton(onClick = onDismiss) { Text("Close") } },
    )
}

@Composable
private fun AddSourceDialog(onDismiss: () -> Unit, onAdd: (String, String, String) -> Unit) {
    var name by remember { mutableStateOf("") }
    var url by remember { mutableStateOf("https://") }
    var lang by remember { mutableStateOf("en") }
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Add custom feed") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                OutlinedTextField(name, { name = it }, label = { Text("Publication name") }, singleLine = true)
                OutlinedTextField(
                    url, { url = it }, label = { Text("RSS / Atom URL (https)") }, singleLine = true,
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Uri),
                )
                ChoiceRow("Language", Languages.supported.map { it.code to it.name }, lang, { lang = it })
            }
        },
        confirmButton = {
            TextButton(onClick = { onAdd(name, url, lang) }, enabled = name.isNotBlank() && url.startsWith("https://") && url.length > 10) { Text("Add") }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text("Cancel") } },
    )
}

// ---------------------------------------------------------------- Categories

@Composable
fun CategoriesScreen(onBack: () -> Unit, vm: SettingsViewModel = hiltViewModel()) {
    val cats by vm.categories.collectAsStateWithLifecycle()
    SubScreen(
        "Categories", onBack,
        actions = {
            TextButton(onClick = { vm.setAllCategories(true) }) { Text("All") }
            TextButton(onClick = { vm.setAllCategories(false) }) { Text("None") }
        },
    ) {
        LazyColumn(Modifier.widthIn(max = 720.dp).fillMaxSize(), contentPadding = PaddingValues(16.dp)) {
            item {
                Text(
                    "Only checked categories appear in your Home feed and quick filters. If none are checked, everything is shown.",
                    fontSize = 12.sp, color = MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.padding(bottom = 8.dp),
                )
            }
            items(cats, key = { it.id }) { c ->
                Row(
                    Modifier.fillMaxWidth().clickable { vm.setCategoryEnabled(c.id, !c.enabled) },
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Checkbox(checked = c.enabled, onCheckedChange = { vm.setCategoryEnabled(c.id, it) })
                    Text(c.name)
                }
            }
        }
    }
}

// ---------------------------------------------------------------- Personalisation

@Composable
fun PersonaliseScreen(onBack: () -> Unit, vm: SettingsViewModel = hiltViewModel()) {
    val p by vm.prefs.collectAsStateWithLifecycle()
    val sources by vm.sources.collectAsStateWithLifecycle()
    var topic by remember { mutableStateOf("") }
    val notifPermission = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { }

    SubScreen("Personalisation", onBack) {
        Column(
            Modifier.widthIn(max = 720.dp).fillMaxSize().verticalScroll(rememberScrollState()).padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp),
        ) {
            Text(
                "Leave a group empty to see everything. Filters apply to Home, Discover and Downloads.",
                fontSize = 12.sp, color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            MultiChoiceRow(
                "Preferred countries (of the publisher)",
                Countries.all.sortedBy { it.second },
                p.preferredCountries, { vm.toggleInSet(Keys.COUNTRIES, it) },
            )
            MultiChoiceRow(
                "Preferred languages",
                Languages.supported.map { it.code to it.name },
                p.preferredLanguages, { vm.toggleInSet(Keys.LANGS, it) },
            )
            MultiChoiceRow(
                "Preferred publications",
                sources.filter { it.feedUrl.isNotBlank() }.map { it.id to it.name },
                p.preferredSources, { vm.toggleInSet(Keys.SOURCES, it) },
            )
            Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                Text("Topics to exclude")
                Text("Stories mentioning these words in the headline or excerpt are hidden.", fontSize = 12.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedTextField(topic, { topic = it }, singleLine = true, modifier = Modifier.weight(1f), label = { Text("e.g. astrology") })
                    Button(onClick = { vm.addExcluded(topic); topic = "" }, enabled = topic.isNotBlank()) { Text("Add") }
                }
                FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    p.excludedTopics.sorted().forEach { t ->
                        InputChip(
                            selected = false, onClick = { vm.toggleInSet(Keys.EXCLUDED, t) }, label = { Text(t) },
                            trailingIcon = { Icon(Icons.Filled.Close, "Remove", Modifier.padding(0.dp)) },
                        )
                    }
                }
            }
            ChoiceRow(
                "Breaking news",
                listOf("indicator" to "Show indicator", "notify" to "Indicator + notification", "off" to "Off"),
                p.breakingMode,
                {
                    vm.set(Keys.BREAKING, it)
                    if (it == "notify" && Build.VERSION.SDK_INT >= 33) notifPermission.launch(Manifest.permission.POST_NOTIFICATIONS)
                },
            )
            ChoiceRow(
                "Sort news by",
                listOf("newest" to "Newest first", "coverage" to "Most covered", "breaking" to "Breaking first"),
                p.sort, { vm.set(Keys.SORT, it) },
            )
            ChoiceRow("Refresh frequency", INTERVAL_OPTIONS, p.refreshIntervalMin, { vm.set(Keys.REFRESH_MIN, it) })
            Spacer(Modifier.height(24.dp))
        }
    }
}
