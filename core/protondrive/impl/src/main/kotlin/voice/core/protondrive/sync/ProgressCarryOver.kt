package voice.core.protondrive.sync

import voice.core.data.BookContent
import voice.core.data.ChapterId

/**
 * Replaces the chapter ids of a stored book with the scanned ones. Proton chapter ids are stable
 * across re-caches, so the listening position carries over per chapter id, not per position.
 */
internal fun BookContent.withChapterIds(newIds: List<ChapterId>): BookContent {
  val current = currentChapter.takeIf { it in newIds } ?: newIds.first()
  return copy(
    chapters = newIds,
    currentChapter = current,
    positionInChapter = if (current == currentChapter) positionInChapter else 0,
  )
}
