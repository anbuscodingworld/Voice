package voice.core.protondrive.impl

import dev.zacsweers.metro.AppScope
import dev.zacsweers.metro.ContributesBinding
import dev.zacsweers.metro.Inject
import dev.zacsweers.metro.SingleIn
import java.io.File
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map
import me.proton.core.accountmanager.domain.AccountManager
import me.proton.core.domain.entity.UserId
import voice.core.protondrive.ProtonAccountInfo
import voice.core.protondrive.ProtonCache
import voice.core.protondrive.ProtonDriveService
import voice.core.protondrive.ProtonFolder
import voice.core.protondrive.ProtonVolume
import voice.core.protondrive.account.ProtonAccountStore
import voice.core.protondrive.drive.DriveRepository
import voice.core.protondrive.sdk.DriveClientProvider
import voice.core.protondrive.sync.ProtonLibrarySync

@SingleIn(AppScope::class)
@ContributesBinding(AppScope::class)
@Inject
class ProtonDriveServiceImpl(
  private val context: android.content.Context,
  private val accountStore: ProtonAccountStore,
  private val accountManager: AccountManager,
  private val clientProvider: DriveClientProvider,
  private val driveRepository: DriveRepository,
  private val sync: ProtonLibrarySync,
  private val cache: ProtonCache,
) : ProtonDriveService {

  override val account: Flow<ProtonAccountInfo> =
    combine(
      accountManager.getPrimaryUserId().map { it?.id },
      accountStore.data,
    ) { userId, stored ->
      ProtonAccountInfo(
        userId = userId ?: stored.userId,
        folderNodeUid = stored.folderNodeUid,
        folderName = stored.folderName,
      )
    }

  override suspend fun getVolumes(): List<ProtonVolume> {
    val userId = currentUserId() ?: return emptyList()
    return driveRepository.getVolumes(userId).map {
      ProtonVolume(rootNodeUidValue = it.rootNodeUidValue)
    }
  }

  override suspend fun getFolders(parentNodeUid: String): List<ProtonFolder> {
    val userId = currentUserId() ?: return emptyList()
    return driveRepository.getFolders(userId, parentNodeUid).map {
      ProtonFolder(nodeUidValue = it.nodeUidValue, name = it.name)
    }
  }

  override suspend fun selectFolder(
    folderNodeUid: String,
    name: String,
  ) {
    accountStore.updateData { it.copy(folderNodeUid = folderNodeUid, folderName = name) }
    sync.sync()
  }

  override suspend fun syncNow() = sync.sync()

  override suspend fun signOut() {
    val userId = accountManager.getPrimaryUserId().first()
    accountStore.updateData { it.copy(userId = null, folderNodeUid = null, folderName = null) }
    cache.evictExcept(null)
    if (userId != null) {
      clientProvider.remove(userId)
      accountManager.removeAccount(userId)
    }
  }

  override suspend fun cacheSizeBytes(): Long =
    File(context.cacheDir, "proton").let { root ->
      if (root.isDirectory) root.walkTopDown().filter { it.isFile }.sumOf { it.length() } else 0L
    }

  override suspend fun clearCache() = cache.evictExcept(null)

  private suspend fun currentUserId(): UserId? = accountManager.getPrimaryUserId().first()
}
