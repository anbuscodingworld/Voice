package voice.core.protondrive.sdk

import android.content.Context
import dev.zacsweers.metro.AppScope
import dev.zacsweers.metro.ContributesBinding
import dev.zacsweers.metro.Inject
import dev.zacsweers.metro.SingleIn
import java.util.UUID
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.isActive
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import me.proton.core.configuration.EnvironmentConfiguration
import me.proton.core.crypto.common.context.CryptoContext
import me.proton.core.domain.entity.UserId
import me.proton.core.key.domain.repository.PublicAddressRepository
import me.proton.core.network.data.ApiProvider
import me.proton.core.user.domain.repository.UserAddressRepository
import me.proton.drive.sdk.ClientHost
import me.proton.drive.sdk.LoggerProvider
import me.proton.drive.sdk.ProtonDriveClient
import me.proton.drive.sdk.ProtonDriveSdk
import me.proton.drive.sdk.entity.ClientCreateRequest
import voice.core.logging.api.Logger

interface DriveClientProvider {

  suspend fun getOrCreate(userId: UserId): Result<ProtonDriveClient>

  suspend fun remove(userId: UserId)
}

/**
 * Creates and caches one [ProtonDriveClient] per signed-in user. The SDK client is backed by the
 * app's ProtonCore wiring: HTTP goes through [CoreSdkHttpClient] (session, refresh, failover), key
 * material through [CoreUserAddressResolver] and [CorePublicAddressResolver].
 *
 * The SDK launches its internal work (response streaming, enumeration callbacks) into the scope
 * handed to [ProtonDriveSdk.protonDriveClientCreate]. That scope must be a [SupervisorJob] scope: a
 * plain scope is cancelled by the first failed child coroutine, which silently kills every later
 * SDK call on that client. A client whose scope is no longer active is rebuilt instead of served
 * from the cache.
 */
@SingleIn(AppScope::class)
@ContributesBinding(AppScope::class)
@Inject
class ProtonDriveClientProvider(
  private val appContext: Context,
  private val apiProvider: ApiProvider,
  private val cryptoContext: CryptoContext,
  private val userAddressRepository: UserAddressRepository,
  private val publicAddressRepository: PublicAddressRepository,
  private val configuration: EnvironmentConfiguration,
) : DriveClientProvider {

  private data class ClientEntry(
    val scope: CoroutineScope,
    val client: ProtonDriveClient,
  )

  private val clients = mutableMapOf<UserId, ClientEntry>()
  private val mutex = Mutex()

  @Volatile private var loggerProvider: LoggerProvider? = null

  override suspend fun getOrCreate(userId: UserId): Result<ProtonDriveClient> = runCatching {
    mutex.withLock {
      val entry = clients[userId]
      if (entry != null && entry.scope.isActive) {
        entry.client
      } else {
        entry?.let(::release)
        createEntry(userId).getOrThrow().also { created -> clients[userId] = created }.client
      }
    }
  }

  override suspend fun remove(userId: UserId) {
    mutex.withLock { clients.remove(userId)?.let(::release) }
  }

  private fun release(entry: ClientEntry) {
    runCatching { entry.client.close() }
      .onFailure { Logger.w(it, "closing a Proton Drive SDK client failed") }
    entry.scope.cancel()
  }

  private suspend fun createEntry(userId: UserId): Result<ClientEntry> = runCatching {
    val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
    ClientEntry(
      scope = scope,
      client =
        ProtonDriveSdk.protonDriveClientCreate(
          coroutineScope = scope,
          host =
            ClientHost(
              userId = userId.id,
              httpClient = CoreSdkHttpClient(userId, apiProvider),
              userAddressResolver =
                CoreUserAddressResolver(userId, cryptoContext, userAddressRepository),
              publicAddressResolver = CorePublicAddressResolver(userId, publicAddressRepository),
            ),
          request =
            ClientCreateRequest(
              baseUrl = configuration.baseUrl.ensureTrailingSlash(),
              loggerProvider = sdkLogger(),
              bindingsLanguage = "kotlin",
              uid = clientUid(appContext, userId),
            ),
        ),
    )
  }

  private suspend fun sdkLogger(): LoggerProvider =
    loggerProvider
      ?: ProtonDriveSdk.loggerProvider { level, category, message ->
          when (level) {
            LoggerProvider.Level.WARN -> Logger.w("[$category] $message")
            LoggerProvider.Level.ERROR -> Logger.w("[$category] $message")
            else -> Logger.d("[$category] $message")
          }
        }
        .also { loggerProvider = it }

  companion object {
    private fun String.ensureTrailingSlash() = if (endsWith("/")) this else "$this/"

    private const val PREFS = "proton_drive_sdk_client"
    private const val KEY_PREFIX = "uid_"

    private fun clientUid(
      context: Context,
      userId: UserId,
    ): String {
      val prefs = context.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
      val key = KEY_PREFIX + userId.id
      return prefs.getString(key, null)
        ?: UUID.randomUUID().toString().also { prefs.edit().putString(key, it).apply() }
    }
  }
}
