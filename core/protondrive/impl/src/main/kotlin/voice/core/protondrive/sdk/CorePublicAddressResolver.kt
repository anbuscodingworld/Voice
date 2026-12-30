package voice.core.protondrive.sdk

import me.proton.core.domain.entity.UserId
import me.proton.core.key.domain.repository.PublicAddressRepository
import me.proton.core.key.domain.repository.getPublicKeysInfoOrNull
import me.proton.drive.sdk.PublicAddressResolver

internal class CorePublicAddressResolver(
  private val userId: UserId,
  private val publicAddressRepository: PublicAddressRepository,
) : PublicAddressResolver {

  override suspend fun getAddressPublicKeys(emailAddress: String): List<ByteArray> {
    val info =
      publicAddressRepository.getPublicKeysInfoOrNull(userId, emailAddress) ?: return emptyList()
    return info.address.keys.map { key -> key.publicKey.key.toByteArray() }
  }
}
