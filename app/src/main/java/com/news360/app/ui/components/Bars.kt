package com.news360.app.ui.components

import androidx.compose.foundation.layout.RowScope
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Search
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight

/** Toolbar shared by the top-level tabs: title plus the search icon required on every main screen. */
@Composable
fun NewsTopBar(title: String, onSearch: (() -> Unit)?, actions: @Composable RowScope.() -> Unit = {}) {
    TopAppBar(
        title = { Text(title, fontFamily = FontFamily.Serif, fontWeight = FontWeight.Bold) },
        actions = {
            actions()
            if (onSearch != null) IconButton(onClick = onSearch) { Icon(Icons.Filled.Search, "Search") }
        },
    )
}
