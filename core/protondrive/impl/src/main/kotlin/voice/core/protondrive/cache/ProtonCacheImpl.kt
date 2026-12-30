package voice.core.protondrive.cache

import android.content.Context
import androidx.core.net.toUri
import dev.zacsweers.metro.AppScope
import dev.zacsweers.metro.ContributesBinding
import dev.zacsweers.metro.Inject
import dev.zacsweers.metro.SingleIn
import java.io.File
import kotlin.time.Instant
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import me.proton.core.domain.entity.UserId
import me.proton.drive.sdk.entity.FileNode
import me.proton.drive.sdk.entity.NodeUid
import voice.core.data.BookContent
import voice.core.data.BookId
import voice.core.data.Chapter
import voice.core.data.ChapterId
import voice.core.data.repo.BookContentRepo
import voice.core.data.repo.BookRepository
import voice.core.data.repo.ChapterRepo
import voice.core.documentfile.FileBasedDocumentFile
import voice.core.logging.api.Logger
import voice.core.protondrive.CacheProgress
import voice.core.protondrive.ProtonCache
import voice.core.protondrive.account.ProtonAccountStore
import voice.core.protondrive.drive.DriveDownloader
import voice.core.protondrive.drive.DriveRepository
import voice.core.protondrive.protonBookUid
import voice.core.protondrive.protonFileNodeUid
import voice.core.protondrive.protonNodeUid
import voice.core.protondrive.sdk.DriveClientProvider
import voice.core.protondrive.sync.withChapterIds
import voice.core.scanner.CacheFileAnalyzer

/**
 * Cache-on-play store for Proton Drive books under `cacheDir/proton/<bookUid>/`. Only the currently
 * playing book is cached; chapters keep their `proton://` uris and [resolve] maps them to the
 * cached files. Covers live outside the evictable cache in `filesDir/covers/proton/`.
 */
@SingleIn(AppScope::class)
@ContributesBinding(AppScope::class)
@Inject
class ProtonCacheImpl(
  private val context: Context,
  private val accountStore: ProtonAccountStore,
  private val clientProvider: DriveClientProvider,
  private val driveRepository: DriveRepository,
  private val downloader: DriveDownloader,
  private val contentRepo: BookContentRepo,
  private val chapterRepo: ChapterRepo,
  private val bookRepository: BookRepository,
  private val fileAnalyzer: CacheFileAnalyzer,
) : ProtonCache {

  private val mutex = Mutex()
  private val _progress = MutableStateFlow<CacheProgress>(CacheProgress.Idle)
  override val progress: StateFlow<CacheProgress> = _progress.asStateFlow()

  private val cacheRoot: File
    get() = File(context.cacheDir, "proton")

  private val coversRoot: File
    get() = File(context.filesDir, "covers/proton")

  override suspend fun ensureCached(bookId: BookId): Boolean = mutex.withLock {
    val account = accountStore.data.first()
    if (!account.signedIn) return@withLock false
    val content = contentRepo.get(bookId) ?: return@withLock false
    val userId = UserId(account.userId!!)
    val client =
      clientProvider.getOrCreate(userId).getOrElse { t ->
        Logger.w(t, "Proton Drive client creation failed")
        return@withLock false
      }
    val bookUid = bookId.protonNodeUid() ?: return@withLock false
    val dir = File(cacheRoot, sanitize(bookUid))
    val storedChapters = chapterRepo.get(content.chapters)
    val files = storedChapters.mapNotNull { chapter ->
      val fileNodeUid = chapter.id.protonFileNodeUid() ?: return@mapNotNull null
      val node = driveRepository.getNode(client, NodeUid(fileNodeUid)) as? FileNode
      if (node == null) {
        Logger.w("Proton Drive file $fileNodeUid not found")
        return@mapNotNull null
      }
      RemoteFile(
        chapterId = chapter.id,
        nodeUid = fileNodeUid,
        name = node.name.getOrNull() ?: fileNodeUid,
        revisionUid = node.activeRevision.uid.value,
        size = node.activeRevision.storageSize,
        lastModifiedMillis =
          node.activeRevision.claimedModificationTime?.toInstant()?.toEpochMilli()
            ?: node.creationTime.toEpochMilli(),
      )
    }
    if (files.isEmpty()) return@withLock false

    files.forEachIndexed { index, file ->
      val target = targetFile(dir, file)
      if (
        target.isFile &&
          target.length() == file.size &&
          target.lastModified() == file.lastModifiedMillis
      ) {
        return@forEachIndexed
      }
      _progress.value = CacheProgress.Downloading(bookId, index, files.size, 0, file.size)
      @Suppress("UNUSED_VARIABLE")
      val hash =
        downloader.download(
          client = client,
          revisionUid = file.revisionUid,
          target = target,
          lastModifiedMillis = file.lastModifiedMillis,
        ) { downloaded ->
          _progress.value =
            CacheProgress.Downloading(bookId, index, files.size, downloaded, file.size)
        }
      Logger.d("Downloaded ${'$'}hash")
    }

    _progress.value = CacheProgress.Scanning(bookId)
    scanIntoLibrary(bookId, content, dir, files)
    _progress.value = CacheProgress.Idle
    true
  }

  /**
   * Runs the scanner over the cache files and replaces the book's chapter rows, carrying the
   * progress over per chapter id.
   */
  private suspend fun scanIntoLibrary(
    bookId: BookId,
    content: BookContent,
    dir: File,
    files: List<RemoteFile>,
  ) {
    val chapters = files.map { file ->
      val target = targetFile(dir, file)
      val metadata = fileAnalyzer.analyze(FileBasedDocumentFile(target))
      Chapter(
        id = file.chapterId,
        name = metadata?.title ?: file.name.substringBeforeLast('.'),
        duration = metadata?.duration ?: 0,
        fileLastModified = Instant.fromEpochMilliseconds(target.lastModified()),
        fileSize = target.length(),
        markData = metadata?.chapters ?: emptyList(),
      )
    }
    if (chapters.any { it.duration <= 0 }) {
      Logger.w("Proton book $bookId has files that could not be analyzed")
    }
    chapterRepo.put(chapters)
    val cover = extractCover(bookId, dir, files)
    bookRepository.updateBook(bookId) { stored ->
      stored
        .withChapterIds(chapters.map { it.id })
        .copy(metadata = stored.metadata.copy(cover = cover ?: stored.metadata.cover))
    }
  }

  private suspend fun extractCover(
    bookId: BookId,
    dir: File,
    files: List<RemoteFile>,
  ): File? {
    coversRoot.mkdirs()
    val out = File(coversRoot, "${sanitize(bookId.value)}.webp")
    if (out.isFile) return out
    val first = files.firstOrNull() ?: return null
    val extracted = fileAnalyzer.extractCover(targetFile(dir, first).toUri(), out)
    return if (extracted == true) out else null
  }

  override fun resolve(chapterId: ChapterId): File? {
    val bookUid = chapterId.protonBookUid() ?: return null
    val fileNodeUid = chapterId.protonFileNodeUid() ?: return null
    val dir = File(cacheRoot, sanitize(bookUid))
    if (!dir.isDirectory) return null
    return dir.listFiles()?.firstOrNull { it.name.startsWith(sanitize(fileNodeUid)) }
  }

  override suspend fun evictExcept(keep: BookId?) {
    val root = cacheRoot
    if (!root.isDirectory) return
    val keepDir = keep?.protonNodeUid()?.let { sanitize(it) }
    root.listFiles()?.forEach { dir ->
      if (dir.name != keepDir) dir.deleteRecursively()
    }
  }

  private fun targetFile(
    dir: File,
    file: RemoteFile,
  ): File = File(dir, sanitize(file.nodeUid) + "." + file.name.substringAfterLast('.', "bin"))

  private data class RemoteFile(
    val chapterId: ChapterId,
    val nodeUid: String,
    val name: String,
    val revisionUid: String,
    val size: Long,
    val lastModifiedMillis: Long,
  )

  companion object {
    fun sanitize(value: String): String =
      value.replace(Regex("[^A-Za-z0-9._-]"), "_").take(120).ifEmpty { "unknown" }
  }
}
