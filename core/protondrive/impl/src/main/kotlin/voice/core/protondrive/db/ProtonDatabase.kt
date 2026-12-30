package voice.core.protondrive.db

import android.content.Context
import androidx.room.Database
import androidx.room.Room
import androidx.room.TypeConverters
import me.proton.core.account.data.db.AccountConverters
import me.proton.core.account.data.db.AccountDatabase
import me.proton.core.account.data.entity.AccountEntity
import me.proton.core.account.data.entity.AccountMetadataEntity
import me.proton.core.account.data.entity.SessionDetailsEntity
import me.proton.core.account.data.entity.SessionEntity
import me.proton.core.auth.data.db.AuthConverters
import me.proton.core.auth.data.db.AuthDatabase
import me.proton.core.auth.data.entity.AuthDeviceEntity
import me.proton.core.auth.data.entity.DeviceSecretEntity
import me.proton.core.auth.data.entity.MemberDeviceEntity
import me.proton.core.challenge.data.db.ChallengeConverters
import me.proton.core.challenge.data.db.ChallengeDatabase
import me.proton.core.challenge.data.entity.ChallengeFrameEntity
import me.proton.core.crypto.android.keystore.CryptoConverters
import me.proton.core.data.room.db.BaseDatabase
import me.proton.core.data.room.db.CommonConverters
import me.proton.core.eventmanager.data.db.EventManagerConverters
import me.proton.core.eventmanager.data.db.EventMetadataDatabase
import me.proton.core.eventmanager.data.entity.EventMetadataEntity
import me.proton.core.featureflag.data.db.FeatureFlagDatabase
import me.proton.core.featureflag.data.entity.FeatureFlagEntity
import me.proton.core.humanverification.data.db.HumanVerificationConverters
import me.proton.core.humanverification.data.db.HumanVerificationDatabase
import me.proton.core.humanverification.data.entity.HumanVerificationEntity
import me.proton.core.key.data.db.KeySaltDatabase
import me.proton.core.key.data.db.PublicAddressDatabase
import me.proton.core.key.data.entity.KeySaltEntity
import me.proton.core.key.data.entity.PublicAddressEntity
import me.proton.core.key.data.entity.PublicAddressInfoEntity
import me.proton.core.key.data.entity.PublicAddressKeyDataEntity
import me.proton.core.key.data.entity.PublicAddressKeyEntity
import me.proton.core.observability.data.db.ObservabilityDatabase
import me.proton.core.observability.data.entity.ObservabilityEventEntity
import me.proton.core.user.data.db.AddressDatabase
import me.proton.core.user.data.db.UserConverters
import me.proton.core.user.data.db.UserDatabase
import me.proton.core.user.data.entity.AddressEntity
import me.proton.core.user.data.entity.AddressKeyEntity
import me.proton.core.user.data.entity.UserEntity
import me.proton.core.user.data.entity.UserKeyEntity

@Suppress("DEPRECATION")
@Database(
  entities =
    [
      AccountEntity::class,
      AccountMetadataEntity::class,
      SessionEntity::class,
      SessionDetailsEntity::class,
      UserEntity::class,
      UserKeyEntity::class,
      AddressEntity::class,
      AddressKeyEntity::class,
      KeySaltEntity::class,
      PublicAddressEntity::class,
      PublicAddressKeyEntity::class,
      PublicAddressInfoEntity::class,
      PublicAddressKeyDataEntity::class,
      HumanVerificationEntity::class,
      FeatureFlagEntity::class,
      ChallengeFrameEntity::class,
      DeviceSecretEntity::class,
      AuthDeviceEntity::class,
      MemberDeviceEntity::class,
      EventMetadataEntity::class,
      ObservabilityEventEntity::class,
    ],
  version = 1,
  exportSchema = false,
)
@TypeConverters(
  CommonConverters::class,
  AccountConverters::class,
  UserConverters::class,
  CryptoConverters::class,
  HumanVerificationConverters::class,
  ChallengeConverters::class,
  AuthConverters::class,
  EventManagerConverters::class,
)
abstract class ProtonDatabase :
  BaseDatabase(),
  AccountDatabase,
  UserDatabase,
  AddressDatabase,
  KeySaltDatabase,
  PublicAddressDatabase,
  HumanVerificationDatabase,
  FeatureFlagDatabase,
  ChallengeDatabase,
  AuthDatabase,
  EventMetadataDatabase,
  ObservabilityDatabase {

  companion object {
    private const val NAME = "voice-proton"

    fun build(context: Context): ProtonDatabase =
      Room.databaseBuilder(context, ProtonDatabase::class.java, NAME).build()
  }
}
