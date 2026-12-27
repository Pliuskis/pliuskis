plugins {
    alias(libs.plugins.pliuskis.android.feature)
    alias(libs.plugins.pliuskis.android.library.compose)
    alias(libs.plugins.pliuskis.android.code.quality)
    alias(libs.plugins.paparazzi)
}

android {
    namespace = "lt.setkus.pliuskis.feature.camera"

    defaultConfig {
        testInstrumentationRunner = "androidx.test.runner.AndroidJUnitRunner"
    }

    packaging {
        resources {
            excludes += listOf("META-INF/INDEX.LIST", "META-INF/io.netty.versions.properties")
        }
    }
}

dependencies {
    implementation(projects.core.data)
    implementation(projects.core.presentation)

    implementation(libs.androidx.activity.compose)
    implementation(libs.androidx.camera.core)
    implementation(libs.androidx.camera.camera2)
    implementation(libs.androidx.camera.lifecycle)
    implementation(libs.androidx.camera.view)

    testImplementation(libs.junit)
    testRuntimeOnly(libs.junit.vintage.engine)

    androidTestImplementation(libs.androidx.compose.ui.test.junit)
    androidTestImplementation(libs.junit.ext)
    androidTestImplementation(libs.androidx.exifinterface)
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
