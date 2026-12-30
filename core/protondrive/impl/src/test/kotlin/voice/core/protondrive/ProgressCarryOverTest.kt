package voice.core.protondrive

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.time.Instant
import voice.core.data.BookCategory
import voice.core.data.BookContent
import voice.core.data.BookMetadata
import voice.core.data.ChapterId
import voice.core.protondrive.sync.withChapterIds

class ProgressCarryOverTest {

  private fun content(chapterIds: List<ChapterId>): BookContent =
    BookContent(
      id = protonFolderBookId("folder"),
      playbackSpeed = 1.5F,
      skipSilence = true,
      isActive = true,
      lastPlayedAt = Instant.fromEpochMilliseconds(1_000),
      addedAt = Instant.fromEpochMilliseconds(500),
      chapters = chapterIds,
      currentChapter = chapterIds[1],
      positionInChapter = 42,
      gain = 3F,
      metadata = BookMetadata("name", null, null, null, null, null, null, null, null, null, false),
      status = BookCategory.CURRENT,
    )

  @Test
  fun `position carries over when the current chapter id survives the rescan`() {
    val old = listOf("a", "b", "c").map { protonChapterId("folder", it) }
    val updated = content(old).withChapterIds(old)
    assertEquals(old[1], updated.currentChapter)
    assertEquals(42, updated.positionInChapter)
    assertEquals(1.5F, updated.playbackSpeed)
    assertEquals(3F, updated.gain)
  }

  @Test
  fun `position resets when the current chapter id is gone`() {
    val old = listOf("a", "b", "c").map { protonChapterId("folder", it) }
    val new = listOf("a", "x", "c").map { protonChapterId("folder", it) }
    val updated = content(old).withChapterIds(new)
    assertEquals(new.first(), updated.currentChapter)
    assertEquals(0, updated.positionInChapter)
  }

  @Test
  fun `ids are replaced in order`() {
    val old = listOf("a", "b").map { protonChapterId("folder", it) }
    val new = listOf("x", "y", "z").map { protonChapterId("folder", it) }
    assertEquals(new, content(old).withChapterIds(new).chapters)
  }
}
