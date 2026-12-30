package voice.core.protondrive.cache

import androidx.core.net.toUri
import androidx.media3.datasource.DataSpec
import dev.zacsweers.metro.AppScope
import dev.zacsweers.metro.BindingContainer
import dev.zacsweers.metro.ContributesTo
import dev.zacsweers.metro.ElementsIntoSet
import dev.zacsweers.metro.Inject
import dev.zacsweers.metro.Provides
import dev.zacsweers.metro.SingleIn
import java.io.IOException
import voice.core.data.ChapterId
import voice.core.data.PROTON_FOLDER_SCHEME
import voice.core.data.PROTON_SCHEME
import voice.core.playback.di.PlaybackScope
import voice.core.playback.di.RemoteUriSchemeHandler
import voice.core.protondrive.ProtonCache

/**
 * Maps `proton://` chapter uris to the cached `file://` files. Playback is cache-on-play: a file
 * that is not cached throws, which surfaces as a playback error.
 */
@SingleIn(AppScope::class)
@Inject
class ProtonUriSchemeHandler(
  private val cache: ProtonCache,
) : RemoteUriSchemeHandler {

  override val scheme: String = PROTON_SCHEME

  override fun resolve(spec: DataSpec): DataSpec {
    if (spec.uri.scheme != PROTON_SCHEME && spec.uri.scheme != PROTON_FOLDER_SCHEME) return spec
    val file =
      cache.resolve(ChapterId(spec.uri))
        ?: throw IOException("Proton file is not cached: ${spec.uri}")
    return spec.buildUpon().setUri(file.toUri()).build()
  }
}

@BindingContainer
@ContributesTo(PlaybackScope::class)
object ProtonUriSchemeModule {

  @Provides
  @ElementsIntoSet
  private fun remoteUriSchemeHandlers(
    handler: ProtonUriSchemeHandler,
  ): Set<RemoteUriSchemeHandler> = setOf(handler)
}
