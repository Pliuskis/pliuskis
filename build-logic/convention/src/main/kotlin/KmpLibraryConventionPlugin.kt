import com.android.build.api.dsl.KotlinMultiplatformAndroidLibraryTarget
import io.gitlab.arturbosch.detekt.extensions.DetektExtension
import lt.setkus.pliuskis.libs
import org.gradle.api.Plugin
import org.gradle.api.Project
import org.gradle.api.plugins.ExtensionAware
import org.gradle.api.tasks.SourceTask
import org.gradle.api.tasks.testing.Test
import org.gradle.kotlin.dsl.configure
import org.gradle.kotlin.dsl.withType
import org.gradle.language.base.plugins.LifecycleBasePlugin
import org.jetbrains.kotlin.gradle.dsl.JvmTarget
import org.jetbrains.kotlin.gradle.dsl.KotlinMultiplatformExtension

class KmpLibraryConventionPlugin : Plugin<Project> {
    override fun apply(target: Project) {
        with(target) {
            with(pluginManager) {
                apply("org.jetbrains.kotlin.multiplatform")
                apply("com.android.kotlin.multiplatform.library")
                apply("com.google.devtools.ksp")
                apply("io.kotest")
                apply("pliuskis.code.quality")
            }

            extensions.configure<KotlinMultiplatformExtension> {
                configureAndroidTarget(this, namespaceFor(path))
                iosArm64()
                iosSimulatorArm64()
                configureSharedTestDependencies(this)
            }

            tasks.withType<Test>().configureEach {
                useJUnitPlatform()
            }

            tasks.register(TEST_TASK) {
                group = LifecycleBasePlugin.VERIFICATION_GROUP
                description = "Runs the commonTest tests on the Android host, like `test` in an Android module."
                dependsOn(HOST_TEST_TASK)
            }

            val buildDir = layout.buildDirectory.get().asFile
            tasks.withType<SourceTask>().matching { it.name.startsWith(KTLINT_TASK_PREFIX) }.configureEach {
                exclude { it.file.startsWith(buildDir) }
            }

            extensions.configure<DetektExtension> {
                source.setFrom(KMP_SOURCE_DIRS)
            }
        }
    }

    private fun configureAndroidTarget(kotlin: KotlinMultiplatformExtension, moduleNamespace: String) {
        (kotlin as ExtensionAware).extensions.configure<KotlinMultiplatformAndroidLibraryTarget>("android") {
            namespace = moduleNamespace
            compileSdk = COMPILE_SDK
            minSdk = MIN_SDK
            compilerOptions.jvmTarget.set(JvmTarget.JVM_11)
            withHostTest { }
        }
    }

    private fun Project.configureSharedTestDependencies(kotlin: KotlinMultiplatformExtension) {
        kotlin.sourceSets.named("commonTest").configure {
            dependencies {
                implementation(libs.findLibrary("kotest.framework.engine").get())
                implementation(libs.findLibrary("kotest.assertions.core").get())
                implementation(libs.findLibrary("turbine").get())
                implementation(libs.findLibrary("kotlinx.coroutines.test").get())
            }
        }
        kotlin.sourceSets.named("androidHostTest").configure {
            dependencies {
                implementation(libs.findLibrary("kotest.runner.junit5").get())
                runtimeOnly(libs.findLibrary("junit.platform.launcher").get())
            }
        }
    }

    private fun namespaceFor(projectPath: String): String = NAMESPACE_ROOT + projectPath.replace(':', '.')

    private companion object {
        const val NAMESPACE_ROOT = "lt.setkus.pliuskis"
        const val KTLINT_TASK_PREFIX = "runKtlint"
        const val TEST_TASK = "test"
        const val HOST_TEST_TASK = "testAndroidHostTest"

        val KMP_SOURCE_DIRS = listOf(
            "src/commonMain/kotlin",
            "src/androidMain/kotlin",
            "src/iosMain/kotlin",
            "src/commonTest/kotlin",
            "src/androidHostTest/kotlin",
            "src/iosTest/kotlin",
            "src/androidDeviceTest/kotlin",
        )
    }
}
