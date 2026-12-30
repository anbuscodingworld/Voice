package voice.core.protondrive.account

import android.content.Context
import dev.zacsweers.metro.AppScope
import dev.zacsweers.metro.BindingContainer
import dev.zacsweers.metro.ContributesTo
import dev.zacsweers.metro.ElementsIntoSet
import dev.zacsweers.metro.Inject
import dev.zacsweers.metro.Provides
import dev.zacsweers.metro.SingleIn
import java.io.File
import kotlinx.serialization.Serializable
import kotlinx.serialization.json.Json
import voice.core.store.Store
import voice.core.store.StoreFactory

@Serializable
data class ProtonAccount(
  val userId: String? = null,
  // the node uid of the Drive folder that holds the audiobooks
  val folderNodeUid: String? = null,
  val folderName: String? = null,
) {
  val signedIn: Boolean
    get() = userId != null
}

private val protonJson = Json { ignoreUnknownKeys = true }

@SingleIn(AppScope::class)
class ProtonAccountStore(store: Store<ProtonAccount>) : Store<ProtonAccount> by store {

  @Inject
  constructor(
    context: Context,
    factory: StoreFactory,
  ) : this(
    factory.createJson(
      serializer = ProtonAccount.serializer(),
      defaultValue = ProtonAccount(),
      json = protonJson,
    ) {
      File(context.filesDir, "protondrive/account.json")
    },
  )
}

@BindingContainer
@ContributesTo(AppScope::class)
object ProtonStores {

  @Provides
  @ElementsIntoSet
  private fun stores(account: ProtonAccountStore): Set<Store<*>> = setOf(account)
}
