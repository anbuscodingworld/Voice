package voice.core.protondrive.di

import android.content.Context
import dev.zacsweers.metro.AppScope
import dev.zacsweers.metro.BindingContainer
import dev.zacsweers.metro.ContributesTo
import dev.zacsweers.metro.Provides
import dev.zacsweers.metro.SingleIn
import me.proton.core.account.domain.entity.AccountType
import me.proton.core.account.domain.repository.AccountRepository
import me.proton.core.accountmanager.data.AccountManagerImpl
import me.proton.core.accountmanager.data.AccountMigratorImpl
import me.proton.core.accountmanager.data.SessionListenerImpl
import me.proton.core.accountmanager.data.SessionManagerImpl
import me.proton.core.accountmanager.data.SessionProviderImpl
import me.proton.core.accountmanager.domain.AccountManager
import me.proton.core.accountmanager.domain.AccountWorkflowHandler
import me.proton.core.accountmanager.domain.SessionManager
import me.proton.core.auth.domain.repository.AuthRepository
import me.proton.core.auth.domain.usecase.PostLoginAccountSetup
import me.proton.core.auth.presentation.DefaultHelpOptionHandler
import me.proton.core.auth.presentation.DefaultUserCheck
import me.proton.core.auth.presentation.HelpOptionHandler
import me.proton.core.challenge.data.ChallengeManagerImpl
import me.proton.core.challenge.domain.ChallengeManager
import me.proton.core.challenge.domain.repository.ChallengeRepository
import me.proton.core.compose.theme.AppTheme
import me.proton.core.configuration.EnvironmentConfiguration
import me.proton.core.crypto.android.aead.AndroidAeadCryptoFactory
import me.proton.core.crypto.android.context.AndroidCryptoContext
import me.proton.core.crypto.android.keystore.AndroidKeyStoreCrypto
import me.proton.core.crypto.android.pgp.GOpenPGPCrypto
import me.proton.core.crypto.android.srp.GOpenPGPSrpChallenge
import me.proton.core.crypto.android.srp.GOpenPGPSrpCrypto
import me.proton.core.crypto.common.context.CryptoContext
import me.proton.core.crypto.common.keystore.KeyStoreCrypto
import me.proton.core.crypto.common.srp.SrpChallenge
import me.proton.core.crypto.common.srp.SrpCrypto
import me.proton.core.domain.entity.AppStore
import me.proton.core.domain.entity.Product
import me.proton.core.featureflag.data.FeatureFlagManagerImpl
import me.proton.core.featureflag.data.local.FeatureFlagLocalDataSourceImpl
import me.proton.core.featureflag.data.remote.FeatureFlagRemoteDataSourceImpl
import me.proton.core.featureflag.data.remote.worker.FeatureFlagWorkerManagerImpl
import me.proton.core.featureflag.data.repository.FeatureFlagRepositoryImpl
import me.proton.core.featureflag.domain.FeatureFlagManager
import me.proton.core.featureflag.domain.FeatureFlagOverrider
import me.proton.core.featureflag.domain.FeatureFlagWorkerManager
import me.proton.core.featureflag.domain.repository.FeatureFlagLocalDataSource
import me.proton.core.featureflag.domain.repository.FeatureFlagRemoteDataSource
import me.proton.core.featureflag.domain.repository.FeatureFlagRepository
import me.proton.core.humanverification.presentation.HumanVerificationApiHost
import me.proton.core.humanverification.presentation.utils.HumanVerificationVersion
import me.proton.core.key.domain.repository.KeySaltRepository
import me.proton.core.key.domain.repository.PrivateKeyRepository
import me.proton.core.network.domain.ApiClient
import me.proton.core.network.domain.server.ServerTimeListener
import me.proton.core.network.domain.server.ServerTimeManager
import me.proton.core.network.domain.serverconnection.DohAlternativesListener
import me.proton.core.network.domain.session.SessionListener
import me.proton.core.network.domain.session.SessionProvider
import me.proton.core.user.data.UserAddressManagerImpl
import me.proton.core.user.data.UserManagerImpl
import me.proton.core.user.data.repository.DomainRepositoryImpl
import me.proton.core.user.data.repository.UserAddressRemoteDataSourceImpl
import me.proton.core.user.data.repository.UserAddressRepositoryImpl
import me.proton.core.user.data.repository.UserLocalDataSourceImpl
import me.proton.core.user.data.repository.UserRemoteDataSourceImpl
import me.proton.core.user.data.repository.UserRepositoryImpl
import me.proton.core.user.domain.UserAddressManager
import me.proton.core.user.domain.UserManager
import me.proton.core.user.domain.repository.DomainRepository
import me.proton.core.user.domain.repository.PassphraseRepository
import me.proton.core.user.domain.repository.UserAddressRemoteDataSource
import me.proton.core.user.domain.repository.UserAddressRepository
import me.proton.core.user.domain.repository.UserLocalDataSource
import me.proton.core.user.domain.repository.UserRemoteDataSource
import me.proton.core.user.domain.repository.UserRepository
import me.proton.core.util.kotlin.CoroutineScopeProvider
import me.proton.core.util.kotlin.DefaultCoroutineScopeProvider
import me.proton.core.util.kotlin.DefaultDispatcherProvider
import me.proton.core.util.kotlin.DispatcherProvider
import voice.core.protondrive.db.ProtonDatabase
import voice.core.protondrive.sdk.ProtonApiClient

@BindingContainer
@ContributesTo(AppScope::class)
object ProtonCoreConfigModule {

  @Provides
  @SingleIn(AppScope::class)
  fun environmentConfiguration(): EnvironmentConfiguration =
    EnvironmentConfiguration.fromMap(
      mapOf(
        "host" to "proton.me",
        "apiPrefix" to "drive-api",
      ),
    )

  @Provides @SingleIn(AppScope::class) fun appStore(): AppStore = AppStore.GooglePlay

  @Provides @SingleIn(AppScope::class) fun product(): Product = Product.Drive

  @Provides @SingleIn(AppScope::class) fun accountType(): AccountType = AccountType.Username

  @Provides @SingleIn(AppScope::class) fun apiClient(): ApiClient = ProtonApiClient

  @Provides
  @SingleIn(AppScope::class)
  fun extraHeaderProvider(): me.proton.core.network.domain.client.ExtraHeaderProvider =
    me.proton.core.network.data.client.ExtraHeaderProviderImpl()

  @Provides fun dohAlternativesListener(): DohAlternativesListener? = null

  @Provides
  @SingleIn(AppScope::class)
  fun featureFlagOverrider(): FeatureFlagOverrider = FeatureFlagOverrider { null }

  @Provides @SingleIn(AppScope::class) fun appTheme(): AppTheme = AppTheme { content -> content() }

  @Provides fun humanVerificationVersion(): HumanVerificationVersion = HumanVerificationVersion.HV3

  @Provides
  @HumanVerificationApiHost
  fun humanVerificationApiHost(configuration: EnvironmentConfiguration): String =
    configuration.hv3Url

  @Provides
  @SingleIn(AppScope::class)
  fun userCheck(
    context: Context,
    accountManager: AccountManager,
    userManager: UserManager,
  ): PostLoginAccountSetup.UserCheck = DefaultUserCheck(context, accountManager, userManager)

  @Provides
  @SingleIn(AppScope::class)
  fun helpOptionHandler(): HelpOptionHandler = DefaultHelpOptionHandler()

  @Provides
  @SingleIn(AppScope::class)
  private fun database(context: Context): ProtonDatabase = ProtonDatabase.build(context)

  @Provides
  @SingleIn(AppScope::class)
  fun authOrchestrator(
    context: Context,
    featureFlagManager: FeatureFlagManager,
  ): me.proton.core.auth.presentation.AuthOrchestrator =
    me.proton.core.auth.presentation.AuthOrchestrator(
      context,
      me.proton.core.auth.data.feature.IsLoginTwoStepEnabledImpl(context, featureFlagManager),
    )
}

@BindingContainer
@ContributesTo(AppScope::class)
object ProtonCoreBindsModule {

  @Provides
  @SingleIn(AppScope::class)
  fun dispatcherProvider(): DispatcherProvider = DefaultDispatcherProvider()

  @Provides
  @SingleIn(AppScope::class)
  fun coroutineScopeProvider(dispatcherProvider: DispatcherProvider): CoroutineScopeProvider =
    DefaultCoroutineScopeProvider(dispatcherProvider)

  @Provides
  @SingleIn(AppScope::class)
  fun keyStoreCrypto(): KeyStoreCrypto = AndroidKeyStoreCrypto.default

  @Provides
  @SingleIn(AppScope::class)
  fun srpCrypto(dispatcherProvider: DispatcherProvider): SrpCrypto =
    GOpenPGPSrpCrypto(dispatcherProvider)

  @Provides @SingleIn(AppScope::class) fun srpChallenge(): SrpChallenge = GOpenPGPSrpChallenge()

  @Provides
  @SingleIn(AppScope::class)
  fun cryptoContext(
    keyStoreCrypto: KeyStoreCrypto,
    srpCrypto: SrpCrypto,
  ): CryptoContext =
    AndroidCryptoContext(
      keyStoreCrypto = keyStoreCrypto,
      aeadCryptoFactory = AndroidAeadCryptoFactory,
      pgpCrypto = GOpenPGPCrypto(),
      srpCrypto = srpCrypto,
    )

  @Provides
  @SingleIn(AppScope::class)
  fun sessionProvider(accountRepository: AccountRepository): SessionProvider =
    SessionProviderImpl(accountRepository)

  @Provides
  @SingleIn(AppScope::class)
  fun sessionListener(sessionManager: () -> SessionManager): SessionListener =
    SessionListenerImpl(
      object : dagger.Lazy<SessionManager> {
        override fun get(): SessionManager = sessionManager()
      },
    )

  @Provides
  @SingleIn(AppScope::class)
  fun accountManagerHolder(
    product: Product,
    scopeProvider: CoroutineScopeProvider,
    accountRepository: AccountRepository,
    authRepository: AuthRepository,
    userManager: UserManager,
    sessionListener: SessionListener,
  ): AccountManagerHolder =
    AccountManagerHolder(
      AccountManagerImpl(
        product,
        scopeProvider,
        accountRepository,
        authRepository,
        userManager,
        sessionListener,
      ),
    )

  @Provides
  @SingleIn(AppScope::class)
  fun accountManager(holder: AccountManagerHolder): AccountManager = holder.impl

  @Provides
  @SingleIn(AppScope::class)
  fun accountWorkflowHandler(holder: AccountManagerHolder): AccountWorkflowHandler = holder.impl

  @Provides
  @SingleIn(AppScope::class)
  fun accountMigrator(
    accountManager: AccountManager,
    accountRepository: AccountRepository,
    userRepository: UserRepository,
    workManager: androidx.work.WorkManager,
  ): me.proton.core.accountmanager.domain.migrator.AccountMigrator =
    AccountMigratorImpl(
      accountManager,
      accountRepository,
      userRepository,
      me.proton.core.accountmanager.data.RefreshUserWorkManager(workManager),
      me.proton.core.accountmanager.data.RefreshAddressesWorkManager(workManager),
      me.proton.core.accountmanager.data.RefreshUserAndAddressesWorkManager(workManager),
    )

  @Provides
  @SingleIn(AppScope::class)
  fun sessionManager(
    sessionListener: SessionListener,
    sessionProvider: SessionProvider,
    authRepository: AuthRepository,
    accountRepository: AccountRepository,
    accountManager: AccountManager,
  ): SessionManager =
    SessionManagerImpl(
      sessionListener,
      sessionProvider,
      authRepository,
      accountRepository,
      accountManager,
      monoClock = { System.currentTimeMillis() },
    )

  @Provides
  @SingleIn(AppScope::class)
  fun clientVersionValidator(): me.proton.core.network.domain.client.ClientVersionValidator =
    me.proton.core.network.data.client.ClientVersionValidatorImpl()

  @Provides
  @SingleIn(AppScope::class)
  fun serverTimeListener(impl: ServerTimeManager): ServerTimeListener = impl

  @Provides
  @SingleIn(AppScope::class)
  fun userManager(
    userRepository: UserRepository,
    userAddressRepository: UserAddressRepository,
    passphraseRepository: PassphraseRepository,
    keySaltRepository: KeySaltRepository,
    privateKeyRepository: PrivateKeyRepository,
    accountRecoveryRepository:
      me.proton.core.accountrecovery.domain.repository.AccountRecoveryRepository,
    cryptoContext: CryptoContext,
    getEncryptedSecret: me.proton.core.auth.domain.usecase.sso.GetEncryptedSecret,
  ): UserManager =
    UserManagerImpl(
      userRepository,
      userAddressRepository,
      passphraseRepository,
      keySaltRepository,
      privateKeyRepository,
      accountRecoveryRepository,
      me.proton.core.user.data.UserAddressKeySecretProvider(passphraseRepository, cryptoContext),
      cryptoContext,
      me.proton.core.user.data.usecase.GenerateSignedKeyList(cryptoContext),
      java.util.Optional.empty(),
      getEncryptedSecret,
    )

  @Provides
  @SingleIn(AppScope::class)
  fun userAddressManager(
    userRepository: UserRepository,
    userAddressRepository: UserAddressRepository,
    privateKeyRepository: PrivateKeyRepository,
    passphraseRepository: PassphraseRepository,
    cryptoContext: CryptoContext,
  ): UserAddressManager =
    UserAddressManagerImpl(
      userRepository,
      userAddressRepository,
      privateKeyRepository,
      me.proton.core.user.data.UserAddressKeySecretProvider(passphraseRepository, cryptoContext),
      me.proton.core.user.data.usecase.GenerateSignedKeyList(cryptoContext),
      java.util.Optional.empty(),
    )

  @Provides
  @SingleIn(AppScope::class)
  fun userRepository(
    apiProvider: me.proton.core.network.data.ApiProvider,
    context: Context,
    product: Product,
    validateServerProof: me.proton.core.auth.domain.usecase.ValidateServerProof,
    scopeProvider: CoroutineScopeProvider,
    userLocalDataSource: UserLocalDataSource,
    userRemoteDataSource: UserRemoteDataSource,
  ): UserRepository =
    UserRepositoryImpl(
      apiProvider,
      context,
      product,
      validateServerProof,
      scopeProvider,
      userLocalDataSource,
      userRemoteDataSource,
    )

  @Provides
  @SingleIn(AppScope::class)
  fun passphraseRepository(impl: UserRepository): PassphraseRepository = impl

  @Provides
  @SingleIn(AppScope::class)
  fun domainRepository(apiProvider: me.proton.core.network.data.ApiProvider): DomainRepository =
    DomainRepositoryImpl(apiProvider)

  @Provides
  @SingleIn(AppScope::class)
  fun userAddressRepository(
    addressDatabase: me.proton.core.user.data.db.AddressDatabase,
    userRepository: UserRepository,
    userAddressRemoteDataSource: UserAddressRemoteDataSource,
    passphraseRepository: PassphraseRepository,
    cryptoContext: CryptoContext,
    scopeProvider: CoroutineScopeProvider,
  ): UserAddressRepository =
    UserAddressRepositoryImpl(
      addressDatabase,
      userRepository,
      userAddressRemoteDataSource,
      me.proton.core.user.data.UserAddressKeySecretProvider(passphraseRepository, cryptoContext),
      cryptoContext,
      scopeProvider,
    )

  @Provides
  @SingleIn(AppScope::class)
  fun userLocalDataSource(
    cryptoContext: CryptoContext,
    userDatabase: me.proton.core.user.data.db.UserDatabase,
  ): UserLocalDataSource = UserLocalDataSourceImpl(cryptoContext, userDatabase)

  @Provides
  @SingleIn(AppScope::class)
  fun userRemoteDataSource(
    apiProvider: me.proton.core.network.data.ApiProvider,
    userLocalDataSource: UserLocalDataSource,
  ): UserRemoteDataSource = UserRemoteDataSourceImpl(apiProvider, userLocalDataSource)

  @Provides
  @SingleIn(AppScope::class)
  fun userAddressRemoteDataSource(
    apiProvider: me.proton.core.network.data.ApiProvider,
    userLocalDataSource: UserLocalDataSource,
  ): UserAddressRemoteDataSource = UserAddressRemoteDataSourceImpl(apiProvider, userLocalDataSource)

  @Provides
  @SingleIn(AppScope::class)
  fun challengeManager(challengeRepository: ChallengeRepository): ChallengeManager =
    ChallengeManagerImpl(challengeRepository)

  @Provides
  @SingleIn(AppScope::class)
  fun featureFlagRepository(
    local: FeatureFlagLocalDataSource,
    remote: FeatureFlagRemoteDataSource,
    workerManager: FeatureFlagWorkerManager,
    observabilityManager: me.proton.core.observability.domain.ObservabilityManager,
    overrider: FeatureFlagOverrider,
    scopeProvider: CoroutineScopeProvider,
  ): FeatureFlagRepository {
    // the constructor is internal in Kotlin metadata but public on the JVM
    val constructor =
      FeatureFlagRepositoryImpl::class
        .java
        .getDeclaredConstructor(
          FeatureFlagLocalDataSource::class.java,
          FeatureFlagRemoteDataSource::class.java,
          FeatureFlagWorkerManager::class.java,
          me.proton.core.observability.domain.ObservabilityManager::class.java,
          FeatureFlagOverrider::class.java,
          CoroutineScopeProvider::class.java,
        )
    constructor.isAccessible = true
    return constructor.newInstance(
      local,
      remote,
      workerManager,
      observabilityManager,
      overrider,
      scopeProvider,
    )
  }

  @Provides
  @SingleIn(AppScope::class)
  fun featureFlagLocalDataSource(
    featureFlagDatabase: me.proton.core.featureflag.data.db.FeatureFlagDatabase,
  ): FeatureFlagLocalDataSource = FeatureFlagLocalDataSourceImpl(featureFlagDatabase)

  @Provides
  @SingleIn(AppScope::class)
  fun featureFlagRemoteDataSource(
    apiProvider: me.proton.core.network.data.ApiProvider,
  ): FeatureFlagRemoteDataSource =
    FeatureFlagRemoteDataSourceImpl(apiProvider, java.util.Optional.empty())

  @Provides
  @SingleIn(AppScope::class)
  fun featureFlagManager(repository: FeatureFlagRepository): FeatureFlagManager {
    // the constructor is internal in Kotlin metadata but public on the JVM
    val constructor =
      FeatureFlagManagerImpl::class.java.getDeclaredConstructor(FeatureFlagRepository::class.java)
    constructor.isAccessible = true
    return constructor.newInstance(repository)
  }

  @Provides
  @SingleIn(AppScope::class)
  fun featureFlagWorkerManager(
    context: Context,
    workManager: androidx.work.WorkManager,
  ): FeatureFlagWorkerManager = FeatureFlagWorkerManagerImpl(context, workManager)
}
