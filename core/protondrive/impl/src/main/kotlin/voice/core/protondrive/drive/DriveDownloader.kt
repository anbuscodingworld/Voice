package voice.core.protondrive.drive

import dev.zacsweers.metro.AppScope
import dev.zacsweers.metro.Inject
import dev.zacsweers.metro.SingleIn
import java.io.File
import java.nio.channels.FileChannel
import java.nio.file.StandardOpenOption
import java.security.MessageDigest
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.withContext
import me.proton.drive.sdk.ProtonDriveClient
import me.proton.drive.sdk.entity.FileDownloaderRequest
import me.proton.drive.sdk.entity.RevisionUid

/**
 * Downloads a remote Drive file via the SDK. The content lands in a temporary file first and is
 * moved into place atomically, so an interrupted download never leaves a half-written file behind.
 */
@SingleIn(AppScope::class)
@Inject
class DriveDownloader {

  /**
   * Downloads the file with revision [revisionUid] into [target], returning the SHA-256 of the
   * downloaded content. The file's last-modified time is set from the revision's claimed
   * modification time so subsequent scans see the file as unchanged.
   */
  suspend fun download(
    client: ProtonDriveClient,
    revisionUid: String,
    target: File,
    lastModifiedMillis: Long,
    onProgress: (Long) -> Unit = {},
  ): String {
    target.parentFile?.mkdirs()
    val temp = File.createTempFile(TEMP_FILE_PREFIX, TEMP_FILE_SUFFIX, target.parentFile)
    try {
      withContext(Dispatchers.IO) {
        val downloader = client.downloader(FileDownloaderRequest(RevisionUid(revisionUid)))
        downloader.use {
          FileChannel.open(
              temp.toPath(),
              StandardOpenOption.CREATE,
              StandardOpenOption.WRITE,
              StandardOpenOption.TRUNCATE_EXISTING,
            )
            .use { channel ->
              it.downloadToStream(downloadScope, channel).use { controller ->
                controller.awaitCompletion()
              }
            }
        }
      }
      if (target.exists()) target.delete()
      if (!temp.renameTo(target)) {
        temp.copyTo(target, overwrite = true)
        temp.delete()
      }
      if (lastModifiedMillis > 0) target.setLastModified(lastModifiedMillis)
      return sha256(target, onProgress)
    } catch (t: Throwable) {
      temp.delete()
      throw t
    }
  }

  companion object {
    const val TEMP_FILE_PREFIX = "voice-proton-"
    const val TEMP_FILE_SUFFIX = ".part"

    private val downloadScope = CoroutineScope(SupervisorJob() + Dispatchers.IO)

    private fun sha256(
      file: File,
      onProgress: (Long) -> Unit,
    ): String {
      val digest = MessageDigest.getInstance("SHA-256")
      file.inputStream().use { input ->
        val buffer = ByteArray(1024 * 1024)
        var read = input.read(buffer)
        var total = 0L
        while (read != -1) {
          digest.update(buffer, 0, read)
          total += read
          onProgress(total)
          read = input.read(buffer)
        }
      }
      return digest.digest().toHexString()
    }

    private fun ByteArray.toHexString(): String = joinToString("") { "%02x".format(it) }
  }
}
