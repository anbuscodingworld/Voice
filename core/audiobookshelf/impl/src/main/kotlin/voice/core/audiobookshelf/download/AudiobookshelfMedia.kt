package voice.core.audiobookshelf.download

import android.content.Context
import androidx.media3.common.MediaItem
import androidx.media3.database.StandaloneDatabaseProvider
import androidx.media3.datasource.DataSource
import androidx.media3.datasource.DataSpec
import androidx.media3.datasource.ResolvingDataSource
import androidx.media3.datasource.cache.CacheDataSource
import androidx.media3.datasource.cache.NoOpCacheEvictor
import androidx.media3.datasource.cache.SimpleCache
import androidx.media3.datasource.okhttp.OkHttpDataSource
import androidx.media3.exoplayer.offline.DownloadRequest
import androidx.media3.exoplayer.offline.Downloader
import androidx.media3.exoplayer.offline.ProgressiveDownloader
import dev.zacsweers.metro.AppScope
import dev.zacsweers.metro.BindingContainer
import dev.zacsweers.metro.ContributesTo
import dev.zacsweers.metro.ElementsIntoSet
import dev.zacsweers.metro.Inject
import dev.zacsweers.metro.Provides
import dev.zacsweers.metro.SingleIn
import java.io.File
import java.io.IOException
import java.util.concurrent.Executor
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import voice.core.audiobookshelf.account.Account
import voice.core.audiobookshelf.account.AccountStore
import voice.core.audiobookshelf.account.PreferencesStore
import voice.core.audiobookshelf.http.AudiobookshelfHttp
import voice.core.audiobookshelf.trackRef
import voice.core.data.AUDIOBOOKSHELF_SCHEME
import voice.core.playback.di.PlaybackScope
import voice.core.playback.di.RemoteUriSchemeHandler

@SingleIn(AppScope::class)
@Inject
internal class AudiobookshelfMedia(
  context: Context,
  private val http: AudiobookshelfHttp,
  private val accountStore: AccountStore,
  private val preferencesStore: PreferencesStore,
  private val sdCard: SdCard,
) {

  val databaseProvider = StandaloneDatabaseProvider(context)

  // perf: no backup: downloads are large and come back from the server
  private val phoneFolder = File(context.noBackupFilesDir, "audiobookshelf/downloads")

  // guard: only one cache may own a folder, so each stays open once it is opened
  private val caches = HashMap<File, SimpleCache>()

  // guard: a cache that reads files which are gone drops them from its index, so the downloads
  // would not come back with the SD card
  fun cache(): SimpleCache? {
    val folder =
      when (runBlocking { preferencesStore.data.first() }.downloadStorage) {
        DownloadStorage.Phone -> phoneFolder
        DownloadStorage.SdCard -> sdCard.folder()
      } ?: return null
    return synchronized(caches) {
      caches.getOrPut(folder) { SimpleCache(folder, NoOpCacheEvictor(), databaseProvider) }
    }
  }

  fun currentAccount(): Account? = runBlocking { accountStore.data.first() }

  fun downloadDataSource(account: Account?, cache: SimpleCache?): DataSource {
    var client = http.client
    val upstream = OkHttpDataSource.Factory { request -> client.newCall(request) }
    val source =
      if (cache == null) upstream.createDataSource()
      else
        CacheDataSource.Factory()
          .setCache(cache)
          .setUpstreamDataSourceFactory(upstream)
          .setCacheWriteDataSinkFactory(null)
          .setFlags(CacheDataSource.FLAG_IGNORE_CACHE_ON_ERROR)
          .createDataSource()

    // guard: the SD card can still hold audio if it was missing during sign-out
    return ResolvingDataSource(
      source,
      object : ResolvingDataSource.Resolver {
        override fun resolveDataSpec(spec: DataSpec): DataSpec {
          val uri = spec.uri.toString()
          if (!isServerFile(uri)) {
            client = http.client
            return spec
          }
          val track =
            account?.trackRef(uri) ?: throw IOException("The track belongs to another account")
          if (!account.sameLogin(currentAccount())) throw IOException("The login changed")
          client = http.authenticatedClient(account)
          return spec
            .buildUpon()
            .setUri("${account.serverUrl}api/items/${track.itemId}/file/${track.ino}")
            .setKey(uri)
            .build()
        }
      },
    )
  }

  fun downloader(
    request: DownloadRequest,
    executor: Executor,
  ): Downloader {
    val cache = cache() ?: return MissingStorageDownloader
    val account = currentAccount()
    return ProgressiveDownloader(
      MediaItem.Builder().setUri(request.uri).setCustomCacheKey(request.customCacheKey).build(),
      CacheDataSource.Factory().setCache(cache).setUpstreamDataSourceFactory {
        downloadDataSource(account, cache = null)
      },
      executor,
    )
  }

  // guard: removals while the SD card is missing leave their files on it
  fun clearCache() {
    val cache = cache() ?: return
    cache.keys.forEach(cache::removeResource)
  }
}

/**
 * Rewrites `abs:` chapter uris to the server's file url. The original uri stays the spec's key, so
 * files the listener downloaded are served from the download cache instead of the network.
 */
@SingleIn(AppScope::class)
@Inject
class AudiobookshelfUriSchemeHandler
internal constructor(
  private val media: AudiobookshelfMedia,
  private val http: AudiobookshelfHttp,
) : RemoteUriSchemeHandler {

  override val scheme: String = AUDIOBOOKSHELF_SCHEME

  override fun resolve(spec: DataSpec): DataSpec {
    val uri = spec.uri.toString()
    if (!isServerFile(uri)) return spec
    val account = media.currentAccount() ?: throw IOException("Not signed in to the server")
    val track = account.trackRef(uri) ?: throw IOException("The track belongs to another account")
    if (!account.sameLogin(media.currentAccount())) throw IOException("The login changed")
    return spec
      .buildUpon()
      .setUri("${account.serverUrl}api/items/${track.itemId}/file/${track.ino}")
      .setKey(uri)
      .build()
  }

  override fun wrapUpstream(upstream: DataSource.Factory): DataSource.Factory = DataSource.Factory {
    // guard: the authenticated client only attaches the token to the server's own urls, so other
    // http playback (free books) is unaffected
    val account = media.currentAccount()
    val client = if (account == null) http.client else http.authenticatedClient(account)
    val okHttp = OkHttpDataSource.Factory { request -> client.newCall(request) }
    val cache = media.cache()
    if (cache == null) {
      okHttp.createDataSource()
    } else {
      CacheDataSource.Factory()
        .setCache(cache)
        .setUpstreamDataSourceFactory(okHttp)
        .setCacheWriteDataSinkFactory(null)
        .setFlags(CacheDataSource.FLAG_IGNORE_CACHE_ON_ERROR)
        .createDataSource()
    }
  }
}

private object MissingStorageDownloader : Downloader {
  override fun download(progressListener: Downloader.ProgressListener?) {
    throw IOException("The SD card is missing")
  }

  override fun cancel() {}

  override fun remove() {}
}

@BindingContainer
@ContributesTo(PlaybackScope::class)
object AudiobookshelfMediaModule {

  @Provides
  @ElementsIntoSet
  private fun remoteUriSchemeHandlers(
    handler: AudiobookshelfUriSchemeHandler,
  ): Set<RemoteUriSchemeHandler> = setOf(handler)
}
