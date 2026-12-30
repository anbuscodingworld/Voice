package voice.core.scanner

import android.net.Uri
import dev.zacsweers.metro.Inject
import java.io.File
import voice.core.documentfile.CachedDocumentFile

/**
 * Public facade over the scanner's media analysis, for modules that scan files outside the library
 * folders, like the Proton Drive cache-on-play.
 */
@Inject
public class CacheFileAnalyzer
internal constructor(
  private val mediaAnalyzer: MediaAnalyzer,
  private val coverExtractor: CoverExtractor,
) {

  public suspend fun analyze(file: CachedDocumentFile): Metadata? = mediaAnalyzer.analyze(file)

  public suspend fun extractCover(
    input: Uri,
    outputFile: File,
  ): Boolean? = coverExtractor.extractCover(input, outputFile)
}
