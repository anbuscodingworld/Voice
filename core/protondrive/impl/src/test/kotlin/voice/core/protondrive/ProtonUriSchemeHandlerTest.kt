package voice.core.protondrive

import androidx.core.net.toUri
import androidx.media3.datasource.DataSpec
import java.io.File
import java.io.IOException
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith
import kotlinx.coroutines.flow.MutableStateFlow
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import voice.core.data.BookId
import voice.core.data.ChapterId
import voice.core.protondrive.cache.ProtonUriSchemeHandler

@RunWith(RobolectricTestRunner::class)
class ProtonUriSchemeHandlerTest {

  private class FakeCache(
    private val files: Map<ChapterId, File>,
  ) : ProtonCache {
    override val progress = MutableStateFlow<CacheProgress>(CacheProgress.Idle)

    override suspend fun ensureCached(bookId: BookId): Boolean = true

    override fun resolve(chapterId: ChapterId): File? = files[chapterId]

    override suspend fun evictExcept(keep: BookId?) {}
  }

  private fun spec(uri: String): DataSpec =
    DataSpec.Builder().setUri(uri.toUri()).setKey(uri).build()

  @Test
  fun `proton uri resolves to the cached file`() {
    val file = File("/cache/proton/book/file.mp3")
    val handler =
      ProtonUriSchemeHandler(
        FakeCache(mapOf(protonChapterId("book", "file") to file)),
      )
    val resolved = handler.resolve(spec("proton://book/file"))
    assertEquals(file.toUri(), resolved.uri)
    // the original uri stays the key, so the download cache can key on it
    assertEquals("proton://book/file", resolved.key)
  }

  @Test
  fun `missing cache file throws`() {
    val handler = ProtonUriSchemeHandler(FakeCache(emptyMap()))
    assertFailsWith<IOException> { handler.resolve(spec("proton://book/missing")) }
  }

  @Test
  fun `other schemes pass through unchanged`() {
    val handler = ProtonUriSchemeHandler(FakeCache(emptyMap()))
    val original = spec("https://example.com/book.mp3")
    assertEquals(original, handler.resolve(original))
  }
}
