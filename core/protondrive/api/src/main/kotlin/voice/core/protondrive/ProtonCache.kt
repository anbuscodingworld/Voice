package voice.core.protondrive

import java.io.File
import kotlinx.coroutines.flow.StateFlow
import voice.core.data.BookId
import voice.core.data.ChapterId

/**
 * Cache-on-play store for Proton Drive books. Proton Drive is end-to-end encrypted and its SDK
 * downloader is stream-based, so random access for the player is unreliable: only the currently
 * playing book is cached under `cacheDir/proton/<bookId>/` and chapters keep their `proton://`
 * uris, which [resolve] maps to the cached `file://`.
 */
public interface ProtonCache {

  /** Progress of the running [ensureCached] call, for the loading state in the UI. */
  public val progress: StateFlow<CacheProgress>

  /**
   * Makes sure all files of [bookId] are in the cache, downloading the missing ones and running the
   * media scanner over the cache files so the book's chapters get their real durations. Returns
   * false when the book could not be cached, e.g. when signed out.
   */
  public suspend fun ensureCached(bookId: BookId): Boolean

  /** The cached local file for a `proton://` chapter id, or null when it is not cached. */
  public fun resolve(chapterId: ChapterId): File?

  /** Deletes every cached book except [keep], e.g. when another book starts playing. */
  public suspend fun evictExcept(keep: BookId?)
}

public sealed interface CacheProgress {

  public data object Idle : CacheProgress

  public data class Downloading(
    val bookId: BookId,
    val fileIndex: Int,
    val fileCount: Int,
    val downloadedBytes: Long,
    val totalBytes: Long,
  ) : CacheProgress

  public data class Scanning(val bookId: BookId) : CacheProgress
}
