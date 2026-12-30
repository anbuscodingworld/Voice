package voice.core.protondrive.sync

import dev.zacsweers.metro.AppScope
import dev.zacsweers.metro.Inject
import dev.zacsweers.metro.SingleIn
import kotlin.time.Instant
import kotlinx.coroutines.flow.first
import me.proton.core.domain.entity.UserId
import voice.core.data.BookCategory
import voice.core.data.BookContent
import voice.core.data.BookId
import voice.core.data.BookMetadata
import voice.core.data.Chapter
import voice.core.data.MarkData
import voice.core.data.isProton
import voice.core.data.repo.BookContentRepo
import voice.core.data.repo.BookRepository
import voice.core.data.repo.ChapterRepo
import voice.core.logging.api.Logger
import voice.core.protondrive.account.ProtonAccountStore
import voice.core.protondrive.drive.DriveFile
import voice.core.protondrive.drive.DriveRepository
import voice.core.protondrive.drive.RemoteBook
import voice.core.protondrive.protonBookId
import voice.core.protondrive.protonChapterId
import voice.core.protondrive.protonFolderBookId
import voice.core.protondrive.protonNodeUid

/**
 * Lists the configured Proton Drive folder (one level: an audio file is a single-file book, a
 * sub-folder with audio files is a folder book) and writes the books into the library with
 * placeholder chapters (duration 0) until the first play caches and scans them.
 */
@SingleIn(AppScope::class)
@Inject
class ProtonLibrarySync(
  private val accountStore: ProtonAccountStore,
  private val driveRepository: DriveRepository,
  private val contentRepo: BookContentRepo,
  private val chapterRepo: ChapterRepo,
  private val bookRepository: BookRepository,
) {

  suspend fun sync() {
    val account = accountStore.data.first()
    val folderNodeUid = account.folderNodeUid
    val userIdValue = account.userId
    if (folderNodeUid == null || userIdValue == null) {
      deactivateAll()
      return
    }
    val userId = UserId(userIdValue)
    val remoteBooks =
      try {
        driveRepository.getFiles(userId, folderNodeUid)
      } catch (e: Exception) {
        Logger.w(e, "Proton Drive library sync failed")
        return
      }
    val onServer = remoteBooks.map { it.bookId() }.toSet()
    val stored = contentRepo.all().filter { it.id.isProton }.associateBy { it.id }
    for (remote in remoteBooks) {
      val bookId = remote.bookId()
      val existing = stored[bookId]
      val chapters = remote.chapters(bookId)
      val unchanged =
        existing != null &&
          existing.isActive &&
          existing.chapters == chapters.map { it.id } &&
          chapters.all { chapter ->
            val row = chapterRepo.get(chapter.id)
            row != null &&
              row.fileSize == chapter.fileSize &&
              row.fileLastModified == chapter.fileLastModified
          }
      if (unchanged) continue
      chapterRepo.put(chapters)
      val content =
        existing?.withChapters(chapters) ?: newContent(bookId, remote, chapters, folderNodeUid)
      contentRepo.put(content)
    }
    val outdated = stored.values.filter { it.id !in onServer && it.isActive }.map { it.id }
    if (outdated.isNotEmpty()) {
      bookRepository.updateBooks(outdated.toSet()) { it.copy(isActive = false) }
    }
    Logger.d("Proton Drive has ${remoteBooks.size} books, ${onServer.size} active")
  }

  private suspend fun deactivateAll() {
    val outdated = contentRepo.all().filter { it.id.isProton && it.isActive }.map { it.id }
    if (outdated.isNotEmpty()) {
      bookRepository.updateBooks(outdated.toSet()) { it.copy(isActive = false) }
    }
  }

  private fun RemoteBook.bookId(): BookId =
    when (this) {
      is RemoteBook.SingleFile -> protonBookId(file.nodeUid)
      is RemoteBook.Folder -> protonFolderBookId(nodeUid)
    }

  private fun RemoteBook.chapters(bookId: BookId): List<Chapter> {
    val bookUid = bookId.protonNodeUid()!!
    return when (this) {
      is RemoteBook.SingleFile -> listOf(file.toChapter(bookUid))
      is RemoteBook.Folder -> files.map { it.toChapter(bookUid) }
    }
  }

  private fun DriveFile.toChapter(bookUid: String): Chapter =
    Chapter(
      id = protonChapterId(bookUid, nodeUid),
      name = name.substringBeforeLast('.').ifEmpty { name },
      // placeholder until the first play caches and scans the file
      duration = 0,
      fileLastModified = Instant.fromEpochMilliseconds(lastModifiedMillis),
      fileSize = size,
      markData = emptyList<MarkData>(),
    )

  private fun newContent(
    bookId: BookId,
    remote: RemoteBook,
    chapters: List<Chapter>,
    folderNodeUid: String,
  ): BookContent =
    BookContent(
      id = bookId,
      playbackSpeed = 1F,
      skipSilence = false,
      isActive = true,
      lastPlayedAt = Instant.fromEpochMilliseconds(0),
      addedAt = Instant.fromEpochMilliseconds(System.currentTimeMillis()),
      chapters = chapters.map { it.id },
      currentChapter = chapters.first().id,
      positionInChapter = 0,
      gain = 0F,
      metadata =
        BookMetadata(
          name = remote.name.ifEmpty { bookId.value },
          author = null,
          album = null,
          title = null,
          genre = null,
          narrator = null,
          series = null,
          part = null,
          cover = null,
          fileLastModified = null,
        ),
      serverLibraryId = "proton:$folderNodeUid",
      status = BookCategory.NOT_STARTED,
    )

  private fun BookContent.withChapters(chapters: List<Chapter>): BookContent {
    return withChapterIds(chapters.map { it.id })
      .copy(
        isActive = true,
        serverLibraryId = serverLibraryId ?: "proton",
      )
  }
}
