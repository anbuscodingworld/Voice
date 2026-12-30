package voice.core.protondrive.sdk

import me.proton.core.network.domain.ApiClient

internal object ProtonApiClient : ApiClient {

  override val appVersionHeader: String = "external-drive-voice@1.0.0"

  override val userAgent: String = "Voice/1.0.0 (Android)"

  override suspend fun shouldUseDoh(): Boolean = true

  override val enableDebugLogging: Boolean = false

  override fun forceUpdate(errorMessage: String) = Unit
}
