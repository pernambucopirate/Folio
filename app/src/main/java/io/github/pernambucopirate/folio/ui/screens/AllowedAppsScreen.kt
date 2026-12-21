@file:OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)

package io.github.pernambucopirate.folio.ui.screens

import io.github.pernambucopirate.folio.i18n.tr

import androidx.compose.foundation.Image
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Android
import androidx.compose.material.icons.filled.Search
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.unit.dp
import io.github.pernambucopirate.folio.data.LibraryData
import io.github.pernambucopirate.folio.focus.LaunchableApp
import io.github.pernambucopirate.folio.ui.AppViewModel
import io.github.pernambucopirate.folio.ui.Nav

@Composable
fun AllowedAppsScreen(vm: AppViewModel, data: LibraryData, nav: Nav) {
    var apps by remember { mutableStateOf<List<LaunchableApp>?>(null) }
    var query by remember { mutableStateOf("") }
    LaunchedEffect(Unit) { apps = vm.loadLaunchableApps() }
    val allowed = data.settings.allowedApps.toSet()
    val shown = remember(apps, query, allowed) {
        apps.orEmpty()
            .filter { query.isBlank() || it.label.contains(query.trim(), ignoreCase = true) }
            .sortedWith(compareByDescending<LaunchableApp> { it.packageName in allowed }.thenBy { it.label.lowercase() })
    }

    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text(tr("Apps liberados no foco")) },
                navigationIcon = { IconButton(onClick = { nav.back() }) { Icon(Icons.AutoMirrored.Filled.ArrowBack, tr("Voltar")) } },
            )
        },
    ) { padding ->
        Column(
            Modifier
                .padding(padding)
                .fillMaxSize()
        ) {
            Text(
                tr("Esses apps continuam abrindo durante o foco pesado. Telefone, teclado e ligações de emergência já são liberados sempre."),
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.padding(horizontal = 16.dp, vertical = 4.dp),
            )
            OutlinedTextField(
                value = query,
                onValueChange = { query = it },
                placeholder = { Text(tr("Buscar app")) },
                leadingIcon = { Icon(Icons.Filled.Search, null) },
                singleLine = true,
                shape = MaterialTheme.shapes.large,
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp, vertical = 8.dp),
            )
            if (apps == null) {
                Box(Modifier.fillMaxWidth().padding(40.dp), contentAlignment = Alignment.Center) { CircularProgressIndicator() }
            } else {
                LazyColumn(contentPadding = PaddingValues(bottom = 24.dp)) {
                    items(shown, key = { it.packageName }) { app ->
                        val checked = app.packageName in allowed
                        ListItem(
                            headlineContent = { Text(app.label) },
                            supportingContent = { Text(app.packageName, style = MaterialTheme.typography.labelSmall) },
                            leadingContent = {
                                val icon = app.icon
                                if (icon != null) {
                                    Image(icon.asImageBitmap(), contentDescription = null, modifier = Modifier.size(40.dp))
                                } else {
                                    Icon(Icons.Filled.Android, null, Modifier.size(40.dp))
                                }
                            },
                            trailingContent = { Switch(checked = checked, onCheckedChange = { vm.toggleAllowedApp(app.packageName) }) },
                            modifier = Modifier.clickable { vm.toggleAllowedApp(app.packageName) },
                        )
                    }
                }
            }
        }
    }
}
