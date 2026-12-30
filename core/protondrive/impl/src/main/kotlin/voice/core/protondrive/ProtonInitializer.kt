package voice.core.protondrive

import android.app.Activity
import android.app.Application
import android.os.Bundle
import dev.zacsweers.metro.AppScope
import dev.zacsweers.metro.ContributesIntoSet
import dev.zacsweers.metro.Inject
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch
import me.proton.core.accountmanager.domain.AccountManager
import voice.core.data.isProton
import voice.core.data.store.CurrentBookStore
import voice.core.initializer.AppInitializer
import voice.core.protondrive.account.ProtonAccountStore
import voice.core.protondrive.sync.ProtonLibrarySync

@ContributesIntoSet(AppScope::class)
@Inject
class ProtonInitializer(
  private val sync: ProtonLibrarySync,
  private val cache: ProtonCache,
  private val currentBookStore: CurrentBookStore,
  private val accountStore: ProtonAccountStore,
  private val accountManager: AccountManager,
) : AppInitializer {

  private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)

  override fun onAppStart(application: Application) {
    // product: after a login the account store learns the user id, so the sync can run
    scope.launch {
      accountManager.getPrimaryUserId().collect { userId ->
        accountStore.updateData { it.copy(userId = userId?.id) }
      }
    }
    scope.launch {
      // order: stale cache cleanup first, the current book's cache survives it
      val current = currentBookStore.data.first()
      cache.evictExcept(current?.takeIf { it.isProton })
      sync.sync()
    }
    application.registerActivityLifecycleCallbacks(
      object : Application.ActivityLifecycleCallbacks {
        private var startedActivities = 0

        override fun onActivityStarted(activity: Activity) {
          if (startedActivities++ == 0) {
            scope.launch { sync.sync() }
          }
        }

        override fun onActivityStopped(activity: Activity) {}

        override fun onActivityCreated(
          activity: Activity,
          savedInstanceState: Bundle?,
        ) {}

        override fun onActivityResumed(activity: Activity) {}

        override fun onActivityPaused(activity: Activity) {}

        override fun onActivitySaveInstanceState(
          activity: Activity,
          outState: Bundle,
        ) {}

        override fun onActivityDestroyed(activity: Activity) {}
      },
    )
  }
}
