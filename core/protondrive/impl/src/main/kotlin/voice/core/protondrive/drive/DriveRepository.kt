package voice.core.protondrive.drive

import dev.zacsweers.metro.AppScope
import dev.zacsweers.metro.Inject
import dev.zacsweers.metro.SingleIn
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.flow.toList
import kotlinx.coroutines.sync.Semaphore
import kotlinx.coroutines.sync.withPermit
import me.proton.core.domain.entity.UserId
import me.proton.drive.sdk.entity.FileNode
import me.proton.drive.sdk.entity.FolderNode
import me.proton.drive.sdk.entity.LegacyNodeUid
import me.proton.drive.sdk.entity.Node
import me.proton.drive.sdk.entity.NodeUid
import voice.core.protondrive.sdk.DriveClientProvider

/**
 * Read-only access to the remote Drive tree through the Proton Drive SDK. The SDK resolves and
 * decrypts node keys and names itself.
 */
@SingleIn(AppScope::class)
@Inject
class DriveRepository(
  private val clientProvider: DriveClientProvider,
) {

  @Suppress("DEPRECATION")
  suspend fun getVolumes(userId: UserId): List<DriveVolume> {
    val client = client(userId)
    val myFiles = client.getMyFilesFolder()
    val uid =
      myFiles.uid as? LegacyNodeUid ?: error("unexpected node uid type: ${myFiles.uid.javaClass}")
    return listOf(
      DriveVolume(
        id = uid.volumeId,
        shareId = myFiles.deprecatedShareId ?: "",
        rootLinkId = uid.linkId,
        rootNodeUidValue = myFiles.uid.value,
      ),
    )
  }

  /**
   * Lists the sub-folders of the folder identified by [folderNodeUid]. The SDK resolves nodes one
   * at a time (one authenticated round trip per child, plus a public-key fetch for each name
   * author), so the children are fetched with limited concurrency instead of serially.
   */
  suspend fun getFolders(
    userId: UserId,
    folderNodeUid: String,
  ): List<DriveFolder> {
    val client = client(userId)
    val children = client.enumerateFolderChildrenNodeUids(NodeUid(folderNodeUid)).toList()
    if (children.isEmpty()) return emptyList()
    val semaphore = Semaphore(NODE_FETCH_CONCURRENCY)
    return coroutineScope {
      children
        .map { childUid ->
          async(Dispatchers.IO) {
            semaphore.withPermit {
              val node = client.getNode(childUid) ?: return@withPermit null
              if (node !is FolderNode) return@withPermit null
              val name = node.name.getOrNull() ?: return@withPermit null
              DriveFolder(nodeUidValue = node.uid.value, name = name)
            }
          }
        }
        .awaitAll()
        .filterNotNull()
        .sortedBy { it.name.lowercase() }
    }
  }

  /**
   * Lists the audio files directly inside [folderNodeUid], plus the audio files of each direct
   * sub-folder (a sub-folder with audio files is a folder book).
   */
  suspend fun getFiles(
    userId: UserId,
    folderNodeUid: String,
  ): List<RemoteBook> {
    val client = client(userId)
    val children = client.enumerateFolderChildrenNodeUids(NodeUid(folderNodeUid)).toList()
    if (children.isEmpty()) return emptyList()
    val semaphore = Semaphore(NODE_FETCH_CONCURRENCY)
    val nodes = coroutineScope {
      children
        .map { childUid ->
          async(Dispatchers.IO) {
            semaphore.withPermit { client.getNode(childUid) }
          }
        }
        .awaitAll()
        .filterNotNull()
    }
    return nodes
      .mapNotNull { node ->
        when (node) {
          is FileNode -> node.toDriveFile()?.let { RemoteBook.SingleFile(it) }
          is FolderNode -> {
            val files = getAudioFiles(client, node.uid.value, semaphore)
            if (files.isEmpty()) {
              null
            } else {
              val name = node.name.getOrNull() ?: node.uid.value
              RemoteBook.Folder(nodeUid = node.uid.value, name = name, files = files)
            }
          }
          else -> null
        }
      }
      .sortedBy { it.name.lowercase() }
  }

  /** Resolves a single node, e.g. to get a file's current revision before downloading it. */
  suspend fun getNode(
    client: me.proton.drive.sdk.ProtonDriveClient,
    nodeUid: NodeUid,
  ): Node? = client.getNode(nodeUid)

  private suspend fun getAudioFiles(
    client: me.proton.drive.sdk.ProtonDriveClient,
    folderNodeUid: String,
    semaphore: Semaphore,
  ): List<DriveFile> {
    val children = client.enumerateFolderChildrenNodeUids(NodeUid(folderNodeUid)).toList()
    if (children.isEmpty()) return emptyList()
    return coroutineScope {
      children
        .map { childUid ->
          async(Dispatchers.IO) {
            semaphore.withPermit {
              val node = client.getNode(childUid) ?: return@withPermit null
              if (node !is FileNode) return@withPermit null
              node.toDriveFile()
            }
          }
        }
        .awaitAll()
        .filterNotNull()
        .sortedBy { it.name.lowercase() }
    }
  }

  private fun FileNode.toDriveFile(): DriveFile? {
    val name = name.getOrNull() ?: return null
    if (!name.isAudioFileName()) return null
    return DriveFile(
      nodeUid = uid.value,
      name = name,
      revisionUid = activeRevision.uid.value,
      size = activeRevision.storageSize,
      lastModifiedMillis =
        activeRevision.claimedModificationTime?.toInstant()?.toEpochMilli()
          ?: creationTime.toEpochMilli(),
    )
  }

  private fun Node.failureDescription(): String =
    (name.exceptionOrNull()?.message ?: errors.firstOrNull()?.message ?: "unknown error")

  private suspend fun client(userId: UserId) =
    clientProvider.getOrCreate(userId).getOrElse { t ->
      throw IllegalStateException(
        "SDK client creation failed: ${t.message ?: t.javaClass.simpleName}",
        t,
      )
    }

  companion object {
    private const val NODE_FETCH_CONCURRENCY = 4
  }
}

sealed interface RemoteBook {

  val name: String

  data class SingleFile(val file: DriveFile) : RemoteBook {
    override val name: String
      get() = file.name.substringBeforeLast('.')
  }

  data class Folder(
    val nodeUid: String,
    override val name: String,
    val files: List<DriveFile>,
  ) : RemoteBook
}

private val audioExtensions =
  setOf(
    "3gp",
    "aac",
    "awb",
    "flac",
    "imy",
    "m4a",
    "m4b",
    "mid",
    "mka",
    "mkv",
    "mp3",
    "mp3package",
    "mp4",
    "mpga",
    "mxmf",
    "oga",
    "ogg",
    "ogx",
    "opus",
    "ota",
    "rtttl",
    "rtx",
    "wav",
    "webm",
    "xmf",
  )

private fun String.isAudioFileName(): Boolean {
  val extension = substringAfterLast('.').lowercase()
  return extension in audioExtensions && extension != this.lowercase()
}
