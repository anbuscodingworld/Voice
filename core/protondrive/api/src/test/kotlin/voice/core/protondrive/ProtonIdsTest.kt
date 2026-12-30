package voice.core.protondrive

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull
import kotlin.test.assertTrue
import voice.core.data.BookId
import voice.core.data.ChapterId
import voice.core.data.isProton
import voice.core.data.isRemote
import voice.core.data.isStreamed

class ProtonIdsTest {

  @Test
  fun `single file book id round trips`() {
    val id = protonBookId("node-uid-1")
    assertEquals("proton://node-uid-1", id.value)
    assertTrue(id.isProton)
    assertTrue(id.isStreamed)
    assertEquals("node-uid-1", id.protonNodeUid())
  }

  @Test
  fun `folder book id round trips`() {
    val id = protonFolderBookId("folder-uid-1")
    assertEquals("proton-folder://folder-uid-1", id.value)
    assertTrue(id.isProton)
    assertTrue(id.isStreamed)
    assertEquals("folder-uid-1", id.protonNodeUid())
  }

  @Test
  fun `chapter id maps back to book and file uid`() {
    val chapter = protonChapterId("book-uid", "file-uid")
    assertEquals("proton://book-uid/file-uid", chapter.value)
    assertEquals("book-uid", chapter.protonBookUid())
    assertEquals("file-uid", chapter.protonFileNodeUid())
  }

  @Test
  fun `other ids are not proton`() {
    val abs = BookId("abs://item/owner/123")
    assertTrue(!abs.isProton)
    assertTrue(!abs.isStreamed || abs.isRemote)
    assertNull(abs.protonNodeUid())
    val local = BookId("file:///storage/emulated/0/book.mp3")
    assertTrue(!local.isProton)
    assertTrue(!local.isStreamed)
    assertNull(ChapterId("content://media/1").protonBookUid())
    assertNull(ChapterId("content://media/1").protonFileNodeUid())
  }

  @Test
  fun `malformed proton chapter ids do not parse`() {
    assertNull(ChapterId("proton://only-book").protonFileNodeUid())
  }
}
