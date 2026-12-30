plugins {
  id("voice.feature")
}

dependencies {
  implementation(projects.core.protondrive.api)
  implementation(projects.core.playback.api)

  implementation(libs.protoncore.auth.presentation)
  implementation(libs.protoncore.account.manager.presentation)
  implementation(libs.protoncore.account.manager.dagger)
  implementation(libs.protoncore.user.dagger)

  implementation(libs.navigation3.ui)
}
