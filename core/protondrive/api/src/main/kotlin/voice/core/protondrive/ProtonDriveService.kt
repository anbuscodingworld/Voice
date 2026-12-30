package voice.core.protondrive

import kotlinx.coroutines.flow.Flow

/** Public facade of the Proton Drive integration for the settings UI. */
public interface ProtonDriveService {

  /** The signed-in account and the configured audiobook folder. */
  public val account: Flow<ProtonAccountInfo>

  /** The browsable volumes (the user's "My Files"). */
  public suspend fun getVolumes(): List<ProtonVolume>

  /** The sub-folders of [parentNodeUid], names decrypted. */
  public suspend fun getFolders(parentNodeUid: String): List<ProtonFolder>

  /** Persists the folder the library syncs from and triggers a sync. */
  public suspend fun selectFolder(folderNodeUid: String, name: String)

  /** Runs a library sync of the configured folder now. */
  public suspend fun syncNow()

  /** Signs out and clears the configured folder. */
  public suspend fun signOut()

  /** Total size of the Proton cache in bytes. */
  public suspend fun cacheSizeBytes(): Long

  /** Deletes every cached Proton book. */
  public suspend fun clearCache()
}

public data class ProtonAccountInfo(
  val userId: String? = null,
  val folderNodeUid: String? = null,
  val folderName: String? = null,
) {
  public val signedIn: Boolean
    get() = userId != null
}

public data class ProtonVolume(
  val rootNodeUidValue: String,
  val name: String = "My Files",
)

public data class ProtonFolder(
  val nodeUidValue: String,
  val name: String,
)
