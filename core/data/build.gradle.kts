plugins {
    alias(libs.plugins.pliuskis.kmp.library)
    alias(libs.plugins.kotlin.serialization)
}

kotlin {
    android {
        withDeviceTest {
            instrumentationRunner = "androidx.test.runner.AndroidJUnitRunner"
        }
        packaging {
            resources {
                excludes += listOf("META-INF/INDEX.LIST", "META-INF/io.netty.versions.properties")
            }
        }
    }

    sourceSets {
        commonMain.dependencies {
            implementation(project(":core:domain"))
            implementation(libs.kotlinx.serialization.json)
            implementation(libs.ktor.client.core)
        }
        androidMain.dependencies {
            implementation(libs.androidx.core.ktx)
            implementation(libs.koin)
            implementation(libs.hiveMqClient)
            implementation(project.dependencies.platform(libs.hiveMqClient.websocket))
            implementation(libs.ktor.client.android)
            implementation(libs.androidx.browser)
            implementation(libs.androidx.exifinterface)
            implementation(libs.play.integrity)
            implementation(libs.firebase.analytics)
            implementation(libs.kotlinx.coroutines.play.services)
        }
        iosMain.dependencies {
            implementation(libs.ktor.client.darwin)
        }
        commonTest.dependencies {
            implementation(libs.ktor.client.mock)
        }
        named("androidHostTest").dependencies {
            implementation(libs.mockk)
            implementation(libs.netty.codec.mqtt)
            implementation(libs.netty.codec.http)
        }
        named("androidDeviceTest").dependencies {
            implementation(libs.junit)
            implementation(libs.junit.ext)
            implementation(libs.androidx.test.runner)
            implementation(libs.androidx.exifinterface)
        }
    }
}

tasks.register("connectedCheck") {
    dependsOn("androidConnectedCheck")
}
