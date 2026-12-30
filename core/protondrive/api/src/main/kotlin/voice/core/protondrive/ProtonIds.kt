package voice.core.protondrive

import voice.core.data.BookId
import voice.core.data.ChapterId
import voice.core.data.PROTON_FOLDER_SCHEME
import voice.core.data.PROTON_SCHEME

/** A single-file book: `proton://<fileNodeUid>`. */
public fun protonBookId(fileNodeUid: String): BookId = BookId("$PROTON_SCHEME://$fileNodeUid")

/** A folder book: `proton-folder://<folderNodeUid>`. */
public fun protonFolderBookId(folderNodeUid: String): BookId =
  BookId("$PROTON_FOLDER_SCHEME://$folderNodeUid")

/** A chapter of a book: `proton://<bookUid>/<fileNodeUid>`. */
public fun protonChapterId(
  bookUid: String,
  fileNodeUid: String,
): ChapterId = ChapterId("$PROTON_SCHEME://$bookUid/$fileNodeUid")

/** The node uid of a `proton://` book id, or null for other ids. */
public fun BookId.protonNodeUid(): String? =
  value
    .takeIf { it.startsWith("$PROTON_SCHEME://") || it.startsWith("$PROTON_FOLDER_SCHEME://") }
    ?.substringAfter("://")
    ?.takeIf { it.isNotEmpty() && '/' !in it }

/** The book (node) uid part of a `proton://<bookUid>/<fileNodeUid>` chapter id. */
public fun ChapterId.protonBookUid(): String? =
  value
    .takeIf { it.startsWith("$PROTON_SCHEME://") }
    ?.substringAfter("$PROTON_SCHEME://")
    ?.substringBefore('/')
    ?.takeIf { it.isNotEmpty() }

/** The file node uid part of a `proton://<bookUid>/<fileNodeUid>` chapter id. */
public fun ChapterId.protonFileNodeUid(): String? =
  value
    .takeIf { it.startsWith("$PROTON_SCHEME://") }
    ?.substringAfter("$PROTON_SCHEME://")
    ?.substringAfter('/', "")
    ?.takeIf { it.isNotEmpty() && '/' !in it }
