package voice.core.playback.di

import androidx.media3.datasource.DataSpec

/**
 * Resolves media uris of a remote scheme (like `abs:` or `proton:`) to a spec the platform data
 * sources can open. [PlaybackModule] dispatches by [scheme] in one `ResolvingDataSource`.
 */
public interface RemoteUriSchemeHandler {

  /** The uri scheme this handler resolves, without the colon, e.g. `abs`. */
  public val scheme: String

  /**
   * Maps [spec] to the spec that should actually be opened. Implementations keep the original uri
   * as the cache key. Throws [java.io.IOException] when the content cannot be played, e.g. when a
   * streamed file is not cached locally.
   */
  public fun resolve(spec: DataSpec): DataSpec

  /**
   * Optionally wraps the http upstream, e.g. to serve downloaded files from a cache and to attach
   * authentication. Only http(s) requests reach it; resolved `file://` uris are opened by the
   * platform data source before.
   */
  public fun wrapUpstream(
    upstream: androidx.media3.datasource.DataSource.Factory,
  ): androidx.media3.datasource.DataSource.Factory = upstream
}
