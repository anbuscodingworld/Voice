package voice.core.protondrive.di

import android.content.Context
import dev.zacsweers.metro.AppScope
import dev.zacsweers.metro.BindingContainer
import dev.zacsweers.metro.ContributesTo
import dev.zacsweers.metro.Provides
import dev.zacsweers.metro.SingleIn
import java.io.File
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import me.proton.core.featureflag.domain.repository.FeatureFlagRepository
import me.proton.core.network.data.ApiManagerFactory
import me.proton.core.network.data.ProtonCookieStore
import me.proton.core.network.domain.ApiClient
import me.proton.core.network.domain.NetworkManager
import me.proton.core.network.domain.NetworkPrefs
import me.proton.core.network.domain.client.ClientIdProvider
import me.proton.core.network.domain.client.ClientVersionValidator
import me.proton.core.network.domain.client.ExtraHeaderProvider
import me.proton.core.network.domain.deviceverification.DeviceVerificationListener
import me.proton.core.network.domain.deviceverification.DeviceVerificationProvider
import me.proton.core.network.domain.feature.FeatureDisabledListener
import me.proton.core.network.domain.humanverification.HumanVerificationListener
import me.proton.core.network.domain.humanverification.HumanVerificationProvider
import me.proton.core.network.domain.interceptor.InterceptorInfo
import me.proton.core.network.domain.scopes.MissingScopeListener
import me.proton.core.network.domain.server.ServerClock
import me.proton.core.network.domain.server.ServerTimeListener
import me.proton.core.network.domain.server.ServerTimeManager
import me.proton.core.network.domain.serverconnection.DohAlternativesListener
import me.proton.core.network.domain.session.SessionListener
import me.proton.core.network.domain.session.SessionProvider
import me.proton.core.util.kotlin.CoroutineScopeProvider
import okhttp3.Cache
import okhttp3.HttpUrl.Companion.toHttpUrl
import okhttp3.Interceptor
import okhttp3.OkHttpClient

/**
 * Ports ProtonCore's network Dagger module to Metro: the same objects the Core modules construct,
 * provided as app bindings.
 */
@BindingContainer
@ContributesTo(AppScope::class)
object ProtonNetworkModule {

  @Provides
  @SingleIn(AppScope::class)
  fun apiProviderHolder(
    apiManagerFactory: ApiManagerFactory,
    sessionProvider: SessionProvider,
    dispatcherProvider: me.proton.core.util.kotlin.DispatcherProvider,
  ): ApiProviderHolder =
    ApiProviderHolder(
      me.proton.core.network.data.ApiProvider(
        apiManagerFactory,
        sessionProvider,
        dispatcherProvider,
      ),
    )

  @Provides
  fun apiProvider(holder: ApiProviderHolder): me.proton.core.network.data.ApiProvider = holder.impl

  @Provides
  @SingleIn(AppScope::class)
  fun networkManager(context: Context): NetworkManager =
    me.proton.core.network.data.NetworkManager(context)

  @Provides
  @SingleIn(AppScope::class)
  fun networkPrefs(context: Context): NetworkPrefs =
    me.proton.core.network.data.NetworkPrefs(context)

  @Provides
  @SingleIn(AppScope::class)
  fun cookieStore(
    context: Context,
    scopeProvider: CoroutineScopeProvider,
  ): ProtonCookieStore = ProtonCookieStore(context, scopeProvider)

  @Provides
  @SingleIn(AppScope::class)
  fun serverTimeManager(): ServerTimeManager = ServerTimeManager {}

  @Provides
  @SingleIn(AppScope::class)
  fun serverClock(serverTimeManager: ServerTimeManager): ServerClock =
    ServerClock(serverTimeManager)

  @Provides fun interceptors(): Set<Pair<InterceptorInfo, Interceptor>> = emptySet()

  @Provides
  @SingleIn(AppScope::class)
  fun apiManagerFactory(
    context: Context,
    configuration: me.proton.core.configuration.EnvironmentConfiguration,
    apiClient: ApiClient,
    clientIdProvider: ClientIdProvider,
    serverTimeListener: ServerTimeListener,
    networkManager: NetworkManager,
    networkPrefs: NetworkPrefs,
    sessionProvider: SessionProvider,
    sessionListener: SessionListener,
    humanVerificationProvider: HumanVerificationProvider,
    humanVerificationListener: HumanVerificationListener,
    deviceVerificationProvider: DeviceVerificationProvider,
    deviceVerificationListener: DeviceVerificationListener,
    missingScopeListener: MissingScopeListener,
    featureDisabledListener: FeatureDisabledListener,
    cookieStore: ProtonCookieStore,
    extraHeaderProvider: ExtraHeaderProvider,
    clientVersionValidator: ClientVersionValidator,
    dohAlternativesListener: DohAlternativesListener?,
    okHttpClient: OkHttpClient,
    interceptors: Set<Pair<InterceptorInfo, Interceptor>>,
  ): ApiManagerFactory =
    ApiManagerFactory(
      configuration.baseUrl.toHttpUrl(),
      apiClient,
      clientIdProvider,
      serverTimeListener,
      networkManager,
      networkPrefs,
      sessionProvider,
      sessionListener,
      humanVerificationProvider,
      humanVerificationListener,
      deviceVerificationProvider,
      deviceVerificationListener,
      missingScopeListener,
      featureDisabledListener,
      cookieStore,
      CoroutineScope(Job() + Dispatchers.Default),
      me.proton.core.network.data.di.Constants.DOH_PROVIDERS_URLS,
      me.proton.core.network.data.di.Constants.ALTERNATIVE_API_SPKI_PINS,
      { Cache(File(context.cacheDir, "protoncore-okhttp"), 10 * 1024 * 1024) },
      extraHeaderProvider,
      clientVersionValidator,
      dohAlternativesListener,
      me.proton.core.network.data.di.Constants.DEFAULT_SPKI_PINS,
      me.proton.core.network.data.di.Constants.ALTERNATIVE_API_SPKI_PINS,
      okHttpClient,
      interceptors,
    )

  @Provides
  @SingleIn(AppScope::class)
  fun featureDisabledListener(
    featureFlagRepository: () -> FeatureFlagRepository,
    sessionProvider: SessionProvider,
  ): FeatureDisabledListener =
    me.proton.core.featureflag.data.listener.FeatureDisabledListenerImpl(
      object : javax.inject.Provider<FeatureFlagRepository> {
        override fun get(): FeatureFlagRepository = featureFlagRepository()
      },
      sessionProvider,
      minimumFetchInterval = kotlin.time.Duration.ZERO,
      monoClock = { System.currentTimeMillis() },
    )
}
