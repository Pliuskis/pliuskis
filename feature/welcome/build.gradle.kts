plugins {
    alias(libs.plugins.pliuskis.android.feature)
    alias(libs.plugins.pliuskis.android.library.compose)
    alias(libs.plugins.pliuskis.android.code.quality)
    alias(libs.plugins.paparazzi)
}

android {
    namespace = "lt.setkus.pliuskis.feature.welcome"

    defaultConfig {
        testInstrumentationRunner = "androidx.test.runner.AndroidJUnitRunner"
    }
}

dependencies {
    implementation(libs.androidx.activity.compose)

    testImplementation(libs.junit)
    testRuntimeOnly(libs.junit.vintage.engine)

    androidTestImplementation(libs.androidx.compose.ui.test.junit)
    androidTestImplementation(libs.junit.ext)
    debugImplementation(libs.androidx.compose.ui.test.manifest)
}

dependencies.constraints {
    add("testImplementation", "com.google.guava:guava") {
        attributes {
            attribute(
                TargetJvmEnvironment.TARGET_JVM_ENVIRONMENT_ATTRIBUTE,
                objects.named(TargetJvmEnvironment::class.java, TargetJvmEnvironment.STANDARD_JVM),
            )
        }
        because("LayoutLib and sdk-common depend on Guava's -jre published variant.")
    }
}
