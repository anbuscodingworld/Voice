package voice.features.protondrive

import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import dev.zacsweers.metro.Inject
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.launch
import me.proton.core.accountmanager.domain.AccountManager
import me.proton.core.accountmanager.presentation.observe
import me.proton.core.accountmanager.presentation.onAccountCreateAddressFailed
import me.proton.core.accountmanager.presentation.onAccountCreateAddressNeeded
import me.proton.core.accountmanager.presentation.onAccountDisabled
import me.proton.core.accountmanager.presentation.onAccountTwoPassModeFailed
import me.proton.core.accountmanager.presentation.onAccountTwoPassModeNeeded
import me.proton.core.accountmanager.presentation.onSessionSecondFactorNeeded
import me.proton.core.auth.presentation.AuthOrchestrator
import me.proton.core.user.domain.UserManager
import voice.core.common.DispatcherProvider
import voice.core.common.MainScope
import voice.core.protondrive.ProtonAccountInfo
import voice.core.protondrive.ProtonDriveService
import voice.core.protondrive.ProtonFolder
import voice.navigation.Navigator

@Inject
class ProtonDriveSettingsViewModel(
  val authOrchestrator: AuthOrchestrator,
  private val accountManager: AccountManager,
  private val userManager: UserManager,
  private val service: ProtonDriveService,
  private val navigator: Navigator,
  dispatcherProvider: DispatcherProvider,
) {

  private val scope = MainScope(dispatcherProvider)

  val account: Flow<ProtonAccountInfo> = service.account

  val accountEmail: Flow<String?> =
    accountManager.getPrimaryUserId().flatMapLatest { userId ->
      if (userId == null) {
        flowOf(null)
      } else {
        userManager.observeUser(userId).map { it?.email }
      }
    }

  var folderPath by mutableStateOf<List<ProtonFolder>>(emptyList())
    private set

  var folders by mutableStateOf<List<ProtonFolder>?>(null)
    private set

  var loading by mutableStateOf(false)
    private set

  var error by mutableStateOf(false)
    private set

  var cacheBytes by mutableStateOf(0L)
    private set

  @Composable
  fun viewState(): ProtonDriveSettingsViewState {
    val accountInfo by remember { account }.collectAsState(initial = ProtonAccountInfo())
    val email by remember { accountEmail }.collectAsState(initial = null)
    return ProtonDriveSettingsViewState(
      signedIn = accountInfo.signedIn,
      email = email,
      folderName = accountInfo.folderName,
      cacheBytes = cacheBytes,
    )
  }

  fun onBack() = navigator.goBack()

  fun startLogin() = authOrchestrator.startAddAccountWorkflow()

  fun registerAccountCallbacks(activity: androidx.fragment.app.FragmentActivity) {
    with(authOrchestrator) {
      accountManager
        .observe(activity.lifecycle, minActiveState = androidx.lifecycle.Lifecycle.State.CREATED)
        .onSessionSecondFactorNeeded { startSecondFactorWorkflow(it) }
        .onAccountTwoPassModeNeeded { startTwoPassModeWorkflow(it) }
        .onAccountCreateAddressNeeded { startChooseAddressWorkflow(it) }
        .onAccountTwoPassModeFailed { event -> disableAccount(event.userId) }
        .onAccountCreateAddressFailed { event -> disableAccount(event.userId) }
        .onAccountDisabled { event -> removeAccount(event.userId) }
    }
  }

  private fun disableAccount(userId: me.proton.core.domain.entity.UserId) {
    scope.launch { accountManager.disableAccount(userId) }
  }

  private fun removeAccount(userId: me.proton.core.domain.entity.UserId) {
    scope.launch { accountManager.removeAccount(userId) }
  }

  fun signOut() {
    scope.launch { service.signOut() }
  }

  fun syncNow() {
    scope.launch { service.syncNow() }
  }

  fun openFolderPicker() {
    scope.launch {
      loading = true
      error = false
      try {
        val volumes = service.getVolumes()
        folderPath = emptyList()
        folders = service.getFolders(volumes.first().rootNodeUidValue)
      } catch (e: Exception) {
        error = true
      } finally {
        loading = false
      }
    }
  }

  fun openFolder(folder: ProtonFolder) {
    scope.launch {
      loading = true
      error = false
      try {
        folderPath = folderPath + folder
        folders = service.getFolders(folder.nodeUidValue)
      } catch (e: Exception) {
        error = true
      } finally {
        loading = false
      }
    }
  }

  fun goUp() {
    scope.launch {
      if (folderPath.isEmpty()) return@launch
      loading = true
      error = false
      try {
        val parent = folderPath.dropLast(1)
        folderPath = parent
        folders =
          if (parent.isEmpty()) {
            val volumes = service.getVolumes()
            service.getFolders(volumes.first().rootNodeUidValue)
          } else {
            service.getFolders(parent.last().nodeUidValue)
          }
      } catch (e: Exception) {
        error = true
      } finally {
        loading = false
      }
    }
  }

  fun selectCurrentFolder() {
    val folder = folderPath.lastOrNull() ?: return
    scope.launch {
      service.selectFolder(folder.nodeUidValue, folder.name)
      folders = null
      folderPath = emptyList()
    }
  }

  fun closeFolderPicker() {
    folders = null
    folderPath = emptyList()
  }

  fun refreshCacheSize() {
    scope.launch { cacheBytes = service.cacheSizeBytes() }
  }

  fun clearCache() {
    scope.launch {
      service.clearCache()
      cacheBytes = 0L
    }
  }
}

data class ProtonDriveSettingsViewState(
  val signedIn: Boolean,
  val email: String?,
  val folderName: String?,
  val cacheBytes: Long,
)
