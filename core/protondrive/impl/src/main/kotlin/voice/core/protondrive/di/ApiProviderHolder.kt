package voice.core.protondrive.di

import me.proton.core.network.data.ApiProvider

/**
 * Holds the single ApiProvider instance; the class carries Dagger's @Singleton, so it is
 * constructed manually instead of constructor-injected by Metro.
 */
class ApiProviderHolder(
  val impl: ApiProvider,
)
