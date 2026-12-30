package voice.core.protondrive.di

import me.proton.core.accountmanager.data.AccountManagerImpl

/**
 * Holds the single AccountManagerImpl instance; the impl's own scope annotation is Dagger's, so it
 * is constructed manually instead of constructor-injected by Metro.
 */
class AccountManagerHolder(
  val impl: AccountManagerImpl,
)
