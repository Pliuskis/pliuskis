plugins {
    alias(libs.plugins.pliuskis.android.feature)
    alias(libs.plugins.pliuskis.android.library.compose)
    alias(libs.plugins.pliuskis.android.code.quality)
    alias(libs.plugins.paparazzi)
}

// The first screens of a signed-out app (PLIUS-93): welcome, the camera explainer and the camera denied screen, with
// the camera permission request, the system photo picker and the app's settings page.
android {
    namespace = "lt.setkus.pliuskis.feature.welcome"

    defaultConfig {
        testInstrumentationRunner = "androidx.test.runner.AndroidJUnitRunner"
    }
}

dependencies {
    // The camera permission request and the photo picker (ActivityResult contracts)
    implementation(libs.androidx.activity.compose)

    // Paparazzi snapshot tests are JUnit 4; the vintage engine runs them on the JUnit Platform
    testImplementation(libs.junit)
    testRuntimeOnly(libs.junit.vintage.engine)

    // Compose UI behaviour tests (instrumented)
    androidTestImplementation(libs.androidx.compose.ui.test.junit)
    androidTestImplementation(libs.junit.ext)
    debugImplementation(libs.androidx.compose.ui.test.manifest)
}

// LayoutLib needs Guava's -jre variant; without this the -android variant wins on the test classpath.
// See https://github.com/cashapp/paparazzi/issues/906
dependencies.constraints {
    add("testImplementation", "com.google.guava:guava") {
        attributes {
            attribute(
                TargetJvmEnvironment.TARGET_JVM_ENVIRONMENT_ATTRIBUTE,
                objects.named(TargetJvmEnvironment::class.java, TargetJvmEnvironment.STANDARD_JVM)
            )
        }
        because("LayoutLib and sdk-common depend on Guava's -jre published variant.")
    }
}
