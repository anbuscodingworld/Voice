package voice.core.protondrive

import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import io.mockk.mockk
import java.io.File
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue
import kotlinx.coroutines.test.runTest
import org.junit.runner.RunWith
import voice.core.protondrive.cache.ProtonCacheImpl

@RunWith(AndroidJUnit4::class)
class ProtonCacheEvictionTest {

  private fun cache(): ProtonCacheImpl {
    val context = ApplicationProvider.getApplicationContext<android.content.Context>()
    return ProtonCacheImpl(
      context = context,
      accountStore = mockk(relaxed = true),
      clientProvider = mockk(relaxed = true),
      driveRepository = mockk(relaxed = true),
      downloader = mockk(relaxed = true),
      contentRepo = mockk(relaxed = true),
      chapterRepo = mockk(relaxed = true),
      bookRepository = mockk(relaxed = true),
      fileAnalyzer = mockk(relaxed = true),
    )
  }

  private fun cacheDir(context: android.content.Context): File = File(context.cacheDir, "proton")

  @Test
  fun `evictExcept keeps only the current book`() = runTest {
    val context = ApplicationProvider.getApplicationContext<android.content.Context>()
    val cache = cache()
    val root = cacheDir(context)
    root.mkdirs()
    val keep =
      File(root, ProtonCacheImpl.sanitize("book-keep")).apply {
        mkdirs()
        File(this, "file.mp3").writeText("keep")
      }
    val other =
      File(root, ProtonCacheImpl.sanitize("book-other")).apply {
        mkdirs()
        File(this, "file.mp3").writeText("other")
      }
    val keepId = protonBookId("book-keep")

    cache.evictExcept(keepId)

    assertTrue(keep.isDirectory)
    assertTrue(File(keep, "file.mp3").isFile)
    assertFalse(other.exists())
  }

  @Test
  fun `evictExcept with null clears everything`() = runTest {
    val context = ApplicationProvider.getApplicationContext<android.content.Context>()
    val cache = cache()
    val root = cacheDir(context)
    root.mkdirs()
    File(root, ProtonCacheImpl.sanitize("book-a")).apply {
      mkdirs()
      File(this, "f.mp3").writeText("a")
    }

    cache.evictExcept(null)

    assertEquals(0, root.listFiles()?.size ?: 0)
  }

  @Test
  fun `resolve maps a chapter id to its cached file`() = runTest {
    val context = ApplicationProvider.getApplicationContext<android.content.Context>()
    val cache = cache()
    val bookUid = "book-uid"
    val fileUid = "file-uid"
    val dir = File(cacheDir(context), ProtonCacheImpl.sanitize(bookUid)).apply { mkdirs() }
    val stored = File(dir, ProtonCacheImpl.sanitize(fileUid) + ".mp3").apply { writeText("x") }

    val resolved = cache.resolve(protonChapterId(bookUid, fileUid))

    assertEquals(stored, resolved)
    assertEquals(null, cache.resolve(protonChapterId(bookUid, "unknown")))
    assertEquals(null, cache.resolve(voice.core.data.ChapterId("file:///local.mp3")))
  }
}
