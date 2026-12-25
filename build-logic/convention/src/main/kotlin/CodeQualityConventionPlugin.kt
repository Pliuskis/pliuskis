import org.gradle.api.Plugin
import org.gradle.api.Project
import org.gradle.kotlin.dsl.configure
import org.gradle.kotlin.dsl.dependencies
import org.jlleitschuh.gradle.ktlint.KtlintExtension

class CodeQualityConventionPlugin : Plugin<Project> {
    override fun apply(project: Project) {
        with(project) {
            with(pluginManager) {
                apply("org.jlleitschuh.gradle.ktlint")
                apply("io.gitlab.arturbosch.detekt")
            }

            extensions.configure<KtlintExtension> {
                filter {
                    exclude { it.file.startsWith(layout.buildDirectory.get().asFile) }
                }
            }

            dependencies {
                add("detektPlugins", "io.gitlab.arturbosch.detekt:detekt-formatting:1.23.8")
            }

            tasks.named("detekt") {
                mustRunAfter(tasks.named("runKtlintFormatOverKotlinScripts"))
            }

            tasks.named("check") {
                dependsOn("detekt")
            }

            tasks.matching { it.name.startsWith("assemble") || it.name.startsWith("bundle") }.configureEach {
                dependsOn("detekt")
            }
        }
    }
}