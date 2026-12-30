@file:OptIn(ExperimentalMaterial3Api::class)

package voice.features.protondrive

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.Button
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.IconButton
import androidx.compose.material3.LargeFlexibleTopAppBar
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.retain.retain
import androidx.compose.ui.Modifier
import androidx.compose.ui.input.nestedscroll.nestedScroll
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.fragment.app.FragmentActivity
import androidx.navigation3.runtime.NavEntry
import dev.zacsweers.metro.AppScope
import dev.zacsweers.metro.BindingContainer
import dev.zacsweers.metro.ContributesTo
import dev.zacsweers.metro.IntoSet
import dev.zacsweers.metro.Provides
import me.proton.core.auth.presentation.onAddAccountResult
import voice.core.common.rootGraphAs
import voice.core.protondrive.ProtonFolder
import voice.core.strings.R as StringsR
import voice.navigation.Destination
import voice.navigation.NavEntryProvider

@ContributesTo(AppScope::class)
interface ProtonDriveSettingsGraph {
  val protonDriveSettingsViewModel: ProtonDriveSettingsViewModel
}

@BindingContainer
@ContributesTo(AppScope::class)
object ProtonDriveSettingsProvider {

  @Provides
  @IntoSet
  fun protonDriveSettingsNavEntryProvider(): NavEntryProvider<*> =
    NavEntryProvider<Destination.ProtonDriveSettings> { key ->
      NavEntry(key) {
        ProtonDriveSettings()
      }
    }
}

@Composable
private fun ProtonDriveSettings() {
  val viewModel = retain {
    rootGraphAs<ProtonDriveSettingsGraph>().protonDriveSettingsViewModel
  }
  val viewState = viewModel.viewState()
  val activity = LocalContext.current as FragmentActivity
  DisposableEffect(Unit) {
    with(viewModel.authOrchestrator) {
      register(activity)
      onAddAccountResult {}
      viewModel.registerAccountCallbacks(activity)
    }
    onDispose { viewModel.authOrchestrator.unregister() }
  }
  LaunchedEffect(Unit) { viewModel.refreshCacheSize() }
  ProtonDriveSettings(
    viewState = viewState,
    folders = viewModel.folders,
    folderPath = viewModel.folderPath,
    loading = viewModel.loading,
    error = viewModel.error,
    onBack = viewModel::onBack,
    onSignIn = viewModel::startLogin,
    onSignOut = viewModel::signOut,
    onOpenFolderPicker = viewModel::openFolderPicker,
    onOpenFolder = viewModel::openFolder,
    onGoUp = viewModel::goUp,
    onSelectCurrentFolder = viewModel::selectCurrentFolder,
    onCloseFolderPicker = viewModel::closeFolderPicker,
    onSyncNow = viewModel::syncNow,
    onClearCache = viewModel::clearCache,
  )
}

@Composable
private fun ProtonDriveSettings(
  viewState: ProtonDriveSettingsViewState,
  folders: List<ProtonFolder>?,
  folderPath: List<ProtonFolder>,
  loading: Boolean,
  error: Boolean,
  onBack: () -> Unit,
  onSignIn: () -> Unit,
  onSignOut: () -> Unit,
  onOpenFolderPicker: () -> Unit,
  onOpenFolder: (ProtonFolder) -> Unit,
  onGoUp: () -> Unit,
  onSelectCurrentFolder: () -> Unit,
  onCloseFolderPicker: () -> Unit,
  onSyncNow: () -> Unit,
  onClearCache: () -> Unit,
) {
  val scrollBehavior = TopAppBarDefaults.exitUntilCollapsedScrollBehavior()
  Scaffold(
    modifier = Modifier.nestedScroll(scrollBehavior.nestedScrollConnection),
    topBar = {
      LargeFlexibleTopAppBar(
        title = { Text(stringResource(StringsR.string.protondrive_settings_title)) },
        navigationIcon = {
          IconButton(onClick = onBack) {
            Text("‹", style = MaterialTheme.typography.headlineMedium)
          }
        },
        scrollBehavior = scrollBehavior,
      )
    },
  ) { innerPadding ->
    LazyColumn(
      modifier = Modifier.fillMaxSize().padding(innerPadding),
      verticalArrangement = Arrangement.spacedBy(8.dp),
    ) {
      if (!viewState.signedIn) {
        item {
          Column(
            modifier = Modifier.fillMaxWidth().padding(24.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
          ) {
            Text(
              text = stringResource(StringsR.string.protondrive_summary),
              style = MaterialTheme.typography.bodyLarge,
            )
            Button(onClick = onSignIn) {
              Text(stringResource(StringsR.string.protondrive_sign_in))
            }
          }
        }
      } else {
        item {
          Column(modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 8.dp)) {
            Text(
              text = viewState.email ?: stringResource(StringsR.string.protondrive_signed_in),
              style = MaterialTheme.typography.titleMedium,
            )
            Text(
              text = stringResource(StringsR.string.protondrive_title),
              style = MaterialTheme.typography.bodyMedium,
              color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
          }
        }
        item {
          Row(
            modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 8.dp),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = androidx.compose.ui.Alignment.CenterVertically,
          ) {
            Column(modifier = Modifier.weight(1F)) {
              Text(
                text = stringResource(StringsR.string.protondrive_folder_label),
                style = MaterialTheme.typography.titleMedium,
              )
              Text(
                text = viewState.folderName ?: "—",
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
              )
            }
            OutlinedButton(onClick = onOpenFolderPicker) {
              Text(stringResource(StringsR.string.protondrive_folder_choose))
            }
          }
        }
        item {
          Row(
            modifier = Modifier.padding(horizontal = 16.dp),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
          ) {
            OutlinedButton(onClick = onSyncNow) {
              Text(stringResource(StringsR.string.protondrive_sync_now))
            }
            OutlinedButton(onClick = onClearCache) {
              Text(stringResource(StringsR.string.protondrive_clear_cache))
            }
          }
        }
        item {
          Row(
            modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 8.dp),
            horizontalArrangement = Arrangement.SpaceBetween,
          ) {
            Text(
              text = stringResource(StringsR.string.protondrive_cache_size),
              style = MaterialTheme.typography.titleMedium,
            )
            Text(
              text = formatBytes(viewState.cacheBytes),
              style = MaterialTheme.typography.bodyMedium,
              color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
          }
        }
        item {
          Row(modifier = Modifier.padding(horizontal = 16.dp)) {
            TextButton(onClick = onSignOut) {
              Text(stringResource(StringsR.string.protondrive_sign_out))
            }
          }
        }
      }
      if (folders != null) {
        item {
          Row(
            modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp),
            horizontalArrangement = Arrangement.SpaceBetween,
          ) {
            TextButton(onClick = onGoUp, enabled = folderPath.isNotEmpty()) {
              Text(stringResource(StringsR.string.protondrive_folder_up))
            }
            TextButton(onClick = onSelectCurrentFolder, enabled = folderPath.isNotEmpty()) {
              Text(stringResource(StringsR.string.protondrive_folder_select))
            }
            TextButton(onClick = onCloseFolderPicker) {
              Text("✕")
            }
          }
        }
        if (loading) {
          item {
            Text(
              stringResource(StringsR.string.protondrive_loading),
              modifier = Modifier.padding(16.dp),
            )
          }
        }
        if (error) {
          item {
            Text(
              stringResource(StringsR.string.protondrive_error),
              modifier = Modifier.padding(16.dp),
            )
          }
        }
        items(folders, key = { it.nodeUidValue }) { folder ->
          Row(
            modifier =
              Modifier.fillMaxWidth()
                .clickable { onOpenFolder(folder) }
                .padding(horizontal = 16.dp, vertical = 12.dp),
            horizontalArrangement = Arrangement.SpaceBetween,
          ) {
            Text(text = folder.name, maxLines = 1, overflow = TextOverflow.Ellipsis)
            Text("›")
          }
        }
      }
      item { Spacer(Modifier.height(24.dp)) }
    }
  }
}

private fun formatBytes(bytes: Long): String {
  if (bytes < 1024) return "$bytes B"
  val units = listOf("KB", "MB", "GB", "TB")
  var value = bytes.toDouble()
  var unit = "B"
  for (u in units) {
    if (value < 1024) break
    value /= 1024
    unit = u
  }
  return "%.1f %s".format(value, unit)
}
