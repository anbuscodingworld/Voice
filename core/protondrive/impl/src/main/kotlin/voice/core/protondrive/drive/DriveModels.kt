package voice.core.protondrive.drive

import me.proton.drive.sdk.entity.LegacyNodeUid

/** The browsable volume: the user's "My Files" folder. */
data class DriveVolume(
  val id: String,
  val shareId: String,
  val rootLinkId: String,
  val rootNodeUidValue: String,
)

/** A browsable remote folder. [nodeUidValue] is the opaque SDK node uid. */
data class DriveFolder(
  val nodeUidValue: String,
  val name: String,
) {
  val linkId: String
    get() = LegacyNodeUid(nodeUidValue).linkId
}

/** A remote audio file. */
data class DriveFile(
  val nodeUid: String,
  val name: String,
  val revisionUid: String,
  val size: Long,
  val lastModifiedMillis: Long,
)
