package voice.core.protondrive.sdk

import me.proton.core.crypto.common.context.CryptoContext
import me.proton.core.domain.entity.UserId
import me.proton.core.key.domain.extension.primary
import me.proton.core.key.domain.useKeys
import me.proton.core.user.domain.entity.AddressId
import me.proton.core.user.domain.entity.UserAddress
import me.proton.core.user.domain.extension.canEncrypt
import me.proton.core.user.domain.extension.canVerify
import me.proton.core.user.domain.repository.UserAddressRepository
import me.proton.drive.sdk.UserAddressResolver
import me.proton.drive.sdk.entity.Address

internal class CoreUserAddressResolver(
  private val userId: UserId,
  private val cryptoContext: CryptoContext,
  private val userAddressRepository: UserAddressRepository,
) : UserAddressResolver {

  override suspend fun getAddress(id: String): Address = findAddress(id).toSdkAddress()

  override suspend fun getDefaultAddress(): Address =
    userAddressRepository
      .getAddresses(userId)
      .firstOrNull { it.enabled && it.keys.isNotEmpty() }
      ?.toSdkAddress() ?: error("No address with keys")

  override suspend fun <T> getAddressPrimaryPrivateKey(
    id: String,
    block: (ByteArray) -> T,
  ): T =
    findAddress(id).useKeys(cryptoContext) {
      block(privateKeyRing.unlockedPrimaryKey.unlockedKey.value)
    }

  override suspend fun <T> getAddressPrivateKeys(
    id: String,
    block: (List<ByteArray>) -> T,
  ): T =
    findAddress(id).useKeys(cryptoContext) {
      block(privateKeyRing.unlockedKeys.map { key -> key.unlockedKey.value })
    }

  private suspend fun findAddress(id: String): UserAddress =
    checkNotNull(userAddressRepository.getAddress(userId, AddressId(id))) {
      "Unknown address: $id"
    }

  private fun UserAddress.toSdkAddress() =
    Address(
      addressId = addressId.id,
      order = order,
      emailAddress = email,
      status = if (enabled) Address.Status.ENABLED else Address.Status.DISABLED,
      keys =
        keys.map { key ->
          Address.Key(
            addressId = key.addressId.id,
            keyId = key.keyId.id,
            active = key.active,
            allowedForEncryption = key.canEncrypt(),
            allowedForVerification = key.canVerify(),
          )
        },
      primaryKeyIndex = keys.indexOf(keys.primary()),
    )
}
