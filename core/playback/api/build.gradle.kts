plugins {
  id("voice.library")
}

dependencies {
  implementation(projects.core.data.api)
  api(projects.core.store.api)

  implementation(libs.media3.exoplayer)

  testImplementation(projects.core.store.impl)
}
