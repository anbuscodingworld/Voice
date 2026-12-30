package voice.core.protondrive.di

import android.content.Context
import androidx.work.WorkManager
import dev.zacsweers.metro.AppScope
import dev.zacsweers.metro.BindingContainer
import dev.zacsweers.metro.ContributesTo
import dev.zacsweers.metro.Provides
import dev.zacsweers.metro.SingleIn
import java.util.Optional
import kotlin.time.TimeSource
import me.proton.core.account.data.db.AccountDatabase
import me.proton.core.account.data.repository.AccountRepositoryImpl
import me.proton.core.account.domain.repository.AccountRepository
import me.proton.core.auth.data.MissingScopeListenerImpl
import me.proton.core.auth.data.db.AuthDatabase
import me.proton.core.auth.data.repository.AuthDeviceLocalDataSourceImpl
import me.proton.core.auth.data.repository.AuthDeviceRemoteDataSourceImpl
import me.proton.core.auth.data.repository.AuthDeviceRepositoryImpl
import me.proton.core.auth.data.repository.AuthRepositoryImpl
import me.proton.core.auth.data.repository.DeviceSecretRepositoryImpl
import me.proton.core.auth.data.repository.MemberDeviceLocalDataSourceImpl
import me.proton.core.auth.domain.repository.AuthDeviceLocalDataSource
import me.proton.core.auth.domain.repository.AuthDeviceRemoteDataSource
import me.proton.core.auth.domain.repository.AuthDeviceRepository
import me.proton.core.auth.domain.repository.AuthRepository
import me.proton.core.auth.domain.repository.DeviceSecretRepository
import me.proton.core.auth.domain.repository.MemberDeviceLocalDataSource
import me.proton.core.auth.domain.usecase.ValidateServerProof
import me.proton.core.auth.domain.usecase.sso.GetEncryptedSecret
import me.proton.core.challenge.data.db.ChallengeDatabase
import me.proton.core.challenge.data.repository.ChallengeRepositoryImpl
import me.proton.core.challenge.domain.repository.ChallengeRepository
import me.proton.core.configuration.EnvironmentConfiguration
import me.proton.core.crypto.common.context.CryptoContext
import me.proton.core.crypto.common.keystore.KeyStoreCrypto
import me.proton.core.domain.entity.Product
import me.proton.core.eventmanager.data.db.EventMetadataDatabase
import me.proton.core.featureflag.data.db.FeatureFlagDatabase
import me.proton.core.humanverification.data.db.HumanVerificationDatabase
import me.proton.core.humanverification.data.repository.HumanVerificationRepositoryImpl
import me.proton.core.humanverification.domain.repository.HumanVerificationRepository
import me.proton.core.key.data.db.KeySaltDatabase
import me.proton.core.key.data.db.PublicAddressDatabase
import me.proton.core.key.data.repository.KeySaltRepositoryImpl
import me.proton.core.key.data.repository.PrivateKeyRepositoryImpl
import me.proton.core.key.data.repository.PublicAddressRepositoryImpl
import me.proton.core.key.domain.repository.KeySaltRepository
import me.proton.core.key.domain.repository.PrivateKeyRepository
import me.proton.core.key.domain.repository.PublicAddressRepository
import me.proton.core.network.data.ApiProvider
import me.proton.core.network.data.di.BaseProtonApiUrl
import me.proton.core.user.data.db.AddressDatabase
import me.proton.core.user.data.db.UserDatabase
import me.proton.core.util.kotlin.CoroutineScopeProvider
import okhttp3.HttpUrl
import okhttp3.HttpUrl.Companion.toHttpUrl
import voice.core.protondrive.db.ProtonDatabase

/**
 * Constructs the ProtonCore implementation classes manually. Their `javax.inject` constructors are
 * not visible to Metro (the artifacts were compiled with Dagger/Hilt, not Metro), so each is built
 * here with the same arguments its Dagger module used.
 */
@BindingContainer
@ContributesTo(AppScope::class)
object ProtonImplsModule {

  @Provides
  @SingleIn(AppScope::class)
  fun workManager(context: Context): WorkManager = WorkManager.getInstance(context)

  @Provides @SingleIn(AppScope::class) fun accountDatabase(db: ProtonDatabase): AccountDatabase = db

  @Provides @SingleIn(AppScope::class) fun authDatabase(db: ProtonDatabase): AuthDatabase = db

  @Provides @SingleIn(AppScope::class) fun userDatabase(db: ProtonDatabase): UserDatabase = db

  @Provides @SingleIn(AppScope::class) fun addressDatabase(db: ProtonDatabase): AddressDatabase = db

  @Provides @SingleIn(AppScope::class) fun keySaltDatabase(db: ProtonDatabase): KeySaltDatabase = db

  @Provides
  @SingleIn(AppScope::class)
  fun publicAddressDatabase(db: ProtonDatabase): PublicAddressDatabase = db

  @Provides
  @SingleIn(AppScope::class)
  fun humanVerificationDatabase(db: ProtonDatabase): HumanVerificationDatabase = db

  @Provides
  @SingleIn(AppScope::class)
  fun featureFlagDatabase(db: ProtonDatabase): FeatureFlagDatabase = db

  @Provides
  @SingleIn(AppScope::class)
  fun challengeDatabase(db: ProtonDatabase): ChallengeDatabase = db

  @Provides
  @SingleIn(AppScope::class)
  fun eventMetadataDatabase(db: ProtonDatabase): EventMetadataDatabase = db

  @Provides
  @SingleIn(AppScope::class)
  fun validateServerProof(): ValidateServerProof = ValidateServerProof()

  @Provides
  @SingleIn(AppScope::class)
  fun getEncryptedSecret(cryptoContext: CryptoContext): GetEncryptedSecret =
    GetEncryptedSecret(cryptoContext)

  @Provides
  @SingleIn(AppScope::class)
  fun accountRepository(
    product: Product,
    accountDatabase: AccountDatabase,
    keyStoreCrypto: KeyStoreCrypto,
  ): AccountRepository = AccountRepositoryImpl(product, accountDatabase, keyStoreCrypto)

  @Provides
  @SingleIn(AppScope::class)
  fun authRepository(
    apiProvider: ApiProvider,
    context: Context,
    product: Product,
    validateServerProof: ValidateServerProof,
  ): AuthRepository = AuthRepositoryImpl(apiProvider, context, product, validateServerProof)

  @Provides
  @SingleIn(AppScope::class)
  fun deviceSecretRepository(authDatabase: AuthDatabase): DeviceSecretRepository =
    DeviceSecretRepositoryImpl(authDatabase)

  @Provides
  @SingleIn(AppScope::class)
  fun authDeviceLocalDataSource(authDatabase: AuthDatabase): AuthDeviceLocalDataSource =
    AuthDeviceLocalDataSourceImpl(authDatabase)

  @Provides
  @SingleIn(AppScope::class)
  fun authDeviceRemoteDataSource(
    apiProvider: ApiProvider,
    cryptoContext: CryptoContext,
  ): AuthDeviceRemoteDataSource = AuthDeviceRemoteDataSourceImpl(apiProvider, cryptoContext)

  @Provides
  @SingleIn(AppScope::class)
  fun authDeviceRepository(
    local: AuthDeviceLocalDataSource,
    remote: AuthDeviceRemoteDataSource,
    scopeProvider: CoroutineScopeProvider,
    workManager: WorkManager,
  ): AuthDeviceRepository = AuthDeviceRepositoryImpl(local, remote, scopeProvider, workManager)

  @Provides
  @SingleIn(AppScope::class)
  fun memberDeviceLocalDataSource(authDatabase: AuthDatabase): MemberDeviceLocalDataSource =
    MemberDeviceLocalDataSourceImpl(authDatabase)

  @Provides
  @SingleIn(AppScope::class)
  fun missingScopeListener(): me.proton.core.network.domain.scopes.MissingScopeListener =
    MissingScopeListenerImpl()

  @Provides
  @SingleIn(AppScope::class)
  fun keySaltRepository(
    keySaltDatabase: KeySaltDatabase,
    apiProvider: ApiProvider,
    scopeProvider: CoroutineScopeProvider,
  ): KeySaltRepository = KeySaltRepositoryImpl(keySaltDatabase, apiProvider, scopeProvider)

  @Provides
  @SingleIn(AppScope::class)
  fun privateKeyRepository(
    apiProvider: ApiProvider,
    validateServerProof: ValidateServerProof,
  ): PrivateKeyRepository = PrivateKeyRepositoryImpl(apiProvider, validateServerProof)

  @Provides
  @SingleIn(AppScope::class)
  fun publicAddressRepository(
    publicAddressDatabase: PublicAddressDatabase,
    apiProvider: ApiProvider,
    scopeProvider: CoroutineScopeProvider,
  ): PublicAddressRepository =
    PublicAddressRepositoryImpl(
      publicAddressDatabase,
      apiProvider,
      scopeProvider,
      Optional.empty(),
    )

  @Provides
  @SingleIn(AppScope::class)
  fun humanVerificationRepository(
    humanVerificationDatabase: HumanVerificationDatabase,
    keyStoreCrypto: KeyStoreCrypto,
  ): HumanVerificationRepository =
    HumanVerificationRepositoryImpl(humanVerificationDatabase, keyStoreCrypto)

  @Provides
  @SingleIn(AppScope::class)
  fun challengeRepository(challengeDatabase: ChallengeDatabase): ChallengeRepository =
    ChallengeRepositoryImpl(challengeDatabase)

  @Provides
  @SingleIn(AppScope::class)
  @BaseProtonApiUrl
  fun baseProtonApiUrl(configuration: EnvironmentConfiguration): HttpUrl =
    configuration.baseUrl.toHttpUrl()

  @Provides
  @SingleIn(AppScope::class)
  fun clientIdProvider(
    @BaseProtonApiUrl baseUrl: HttpUrl,
    cookieStore: me.proton.core.network.data.ProtonCookieStore,
  ): me.proton.core.network.domain.client.ClientIdProvider =
    me.proton.core.network.data.client.ClientIdProviderImpl(baseUrl, cookieStore)

  @Provides
  @SingleIn(AppScope::class)
  fun deviceVerificationProvider():
    me.proton.core.network.domain.deviceverification.DeviceVerificationProvider =
    me.proton.core.humanverification.data.DeviceVerificationProviderImpl(TimeSource.Monotonic)

  @Provides
  @SingleIn(AppScope::class)
  fun humanVerificationProvider(
    repository: HumanVerificationRepository,
  ): me.proton.core.network.domain.humanverification.HumanVerificationProvider =
    me.proton.core.humanverification.data.HumanVerificationProviderImpl(repository)

  @Provides
  @SingleIn(AppScope::class)
  fun humanVerificationListener(
    repository: HumanVerificationRepository,
  ): me.proton.core.network.domain.humanverification.HumanVerificationListener =
    me.proton.core.humanverification.data.HumanVerificationListenerImpl(repository)

  @Provides
  @SingleIn(AppScope::class)
  fun deviceVerificationListener(
    provider: me.proton.core.network.domain.deviceverification.DeviceVerificationProvider,
    srpChallenge: me.proton.core.crypto.common.srp.SrpChallenge,
  ): me.proton.core.network.domain.deviceverification.DeviceVerificationListener =
    me.proton.core.humanverification.data.DeviceVerificationListenerImpl(provider, srpChallenge)

  @Provides
  @SingleIn(AppScope::class)
  fun accountRecoveryRepository(
    apiProvider: ApiProvider,
    validateServerProof: ValidateServerProof,
  ): me.proton.core.accountrecovery.domain.repository.AccountRecoveryRepository =
    me.proton.core.accountrecovery.data.repository.AccountRecoveryRepositoryImpl(
      apiProvider,
      validateServerProof,
    )

  @Provides
  @SingleIn(AppScope::class)
  fun observabilityDatabase(
    db: ProtonDatabase,
  ): me.proton.core.observability.data.db.ObservabilityDatabase = db

  @Provides
  @SingleIn(AppScope::class)
  fun observabilityManager(
    context: Context,
    observabilityDatabase: me.proton.core.observability.data.db.ObservabilityDatabase,
    scopeProvider: CoroutineScopeProvider,
    workManager: WorkManager,
  ): me.proton.core.observability.domain.ObservabilityManager {
    // the constructor is internal in Kotlin metadata but public on the JVM
    val constructor =
      me.proton.core.observability.domain.ObservabilityManager::class
        .java
        .getDeclaredConstructor(
          me.proton.core.observability.domain.usecase.IsObservabilityEnabled::class.java,
          me.proton.core.observability.domain.ObservabilityRepository::class.java,
          CoroutineScopeProvider::class.java,
          me.proton.core.observability.domain.ObservabilityWorkerManager::class.java,
        )
    constructor.isAccessible = true
    return constructor.newInstance(
      me.proton.core.observability.data.IsObservabilityEnabledImpl(context),
      me.proton.core.observability.data.ObservabilityRepositoryImpl(observabilityDatabase),
      scopeProvider,
      me.proton.core.observability.data.worker.ObservabilityWorkerManagerImpl(workManager),
    )
  }
}
