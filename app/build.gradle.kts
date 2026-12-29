import com.android.build.api.artifact.SingleArtifact
import java.io.StringReader
import java.util.Properties

plugins {
    alias(libs.plugins.pliuskis.android.application.compose)
    alias(libs.plugins.pliuskis.android.application)
    alias(libs.plugins.secrets)
    alias(libs.plugins.pliuskis.android.code.quality)
}

val versionFile = rootProject.layout.projectDirectory.file("version.properties")
val versionProperties =
    Properties().apply {
        load(StringReader(providers.fileContents(versionFile).asText.get()))
    }

val secretsProperties =
    Properties().apply {
        listOf("default.secrets.properties", "secrets.properties")
            .map { rootProject.layout.projectDirectory.file(it) }
            .filter { it.asFile.exists() }
            .forEach { load(StringReader(providers.fileContents(it).asText.get())) }
    }

val uploadStoreFile = providers.gradleProperty("pliuskisUploadStoreFile").orNull

fun requiredGradleProperty(name: String): String =
    checkNotNull(providers.gradleProperty(name).orNull) { "$name is missing, but pliuskisUploadStoreFile is set" }

fun redirectScheme(key: String): String {
    val redirectUri = checkNotNull(secretsProperties.getProperty(key)) { "$key is missing in the secrets files" }
    return redirectUri.trim().removeSurrounding("\"").substringBefore("://")
}

android {
    namespace = "lt.setkus.pliuskis"
    buildFeatures.buildConfig = true

    defaultConfig {
        applicationId = "lt.setkus.pliuskis"
        versionCode = providers.gradleProperty("pliuskisVersionCode").map(String::toInt).getOrElse(1)
        versionName =
            checkNotNull(versionProperties.getProperty("VERSION_NAME")) {
                "VERSION_NAME is missing in version.properties"
            }

        testInstrumentationRunner = "lt.setkus.pliuskis.PliuskisTestRunner"
    }

    signingConfigs {
        if (uploadStoreFile != null) {
            create("upload") {
                storeFile = file(uploadStoreFile)
                storePassword = requiredGradleProperty("pliuskisUploadStorePassword")
                keyAlias = requiredGradleProperty("pliuskisUploadKeyAlias")
                keyPassword = requiredGradleProperty("pliuskisUploadKeyPassword")
            }
        }
    }

    buildTypes {
        debug {
            applicationIdSuffix = ".debug"
            manifestPlaceholders["signInRedirectScheme"] = redirectScheme("DEBUG_COGNITO_REDIRECT_URI")
        }
        release {
            manifestPlaceholders["signInRedirectScheme"] = redirectScheme("COGNITO_REDIRECT_URI")
            signingConfig = signingConfigs.findByName("upload")
            isMinifyEnabled = false
            proguardFiles(
                getDefaultProguardFile("proguard-android-optimize.txt"),
                "proguard-rules.pro",
            )
        }
    }

    packaging {
        resources {
            excludes += listOf("META-INF/INDEX.LIST", "META-INF/io.netty.versions.properties")
        }
    }

    testOptions.unitTests.all { it.useJUnitPlatform() }
}

secrets {
    propertiesFileName = "secrets.properties"
    defaultPropertiesFileName = "default.secrets.properties"
}

abstract class CheckNoClientCertificate : DefaultTask() {
    @get:InputFiles
    @get:PathSensitive(PathSensitivity.RELATIVE)
    abstract val mergedAssets: DirectoryProperty

    @get:OutputDirectory
    abstract val checkedAssets: DirectoryProperty

    @get:Inject
    abstract val fileSystem: FileSystemOperations

    @TaskAction
    fun passAssetsWithoutCertificate() {
        val assets = mergedAssets.get().asFile
        val certificates =
            assets
                .walkTopDown()
                .filter { it.isFile && it.extension.equals("p12", ignoreCase = true) }
                .map { it.relativeTo(assets).path }
                .sorted()
                .toList()
        check(certificates.isEmpty()) {
            "The app ships no client certificate, but the assets contain ${certificates.joinToString()}. " +
                "Delete it from the asset folder (src/<source set>/assets of app or a library module)."
        }
        fileSystem.sync {
            from(assets)
            into(checkedAssets)
        }
    }
}

androidComponents {
    onVariants { variant ->
        val name = variant.name.replaceFirstChar { it.uppercase() }
        val check = tasks.register<CheckNoClientCertificate>("check${name}NoClientCertificate")
        variant.artifacts
            .use(check)
            .wiredWithDirectories(CheckNoClientCertificate::mergedAssets, CheckNoClientCertificate::checkedAssets)
            .toTransform(SingleArtifact.ASSETS)
    }
}

dependencies {
    implementation(projects.feature.devices)
    implementation(projects.feature.control)
    implementation(projects.feature.signin)
    implementation(projects.feature.welcome)
    implementation(projects.feature.camera)
    implementation(projects.feature.scan)
    implementation(projects.feature.plants)

    implementation(projects.core.domain)
    implementation(projects.core.data)
    implementation(projects.core.presentation)
    implementation(projects.core.designsystem)

    implementation(libs.androidx.lifecycle.ktx)

    implementation(libs.androidx.compose.ui)
    implementation(libs.androidx.compose.ui.graphics)
    implementation(libs.androidx.navigation.compose)
    implementation(libs.androidx.lifecycle.runtimeCompose)

    implementation(libs.koin)
    implementation(libs.koin.compose)

    implementation(libs.timber)

    implementation(libs.androidx.compose.material3)
    implementation(libs.androidx.compose.ui.tooling.preview)
    debugImplementation(libs.androidx.compose.ui.tooling)
    implementation(libs.androidx.activity.compose)
    implementation(libs.androidx.core.splashscreen)
    implementation(libs.androidx.lifecycle.viewmodel.compose)
    implementation(libs.androidx.compose.runtime.livedata)

    implementation(libs.androidx.core.ktx)
    implementation(libs.androidx.work.runtime.ktx)

    implementation(libs.androidx.appcompat)
    implementation(libs.android.material)

    testImplementation(libs.kotest.runner.junit5)
    testImplementation(libs.kotest.assertions.core)

    androidTestImplementation(libs.androidx.compose.ui.test.junit)
    debugImplementation(libs.androidx.compose.ui.test.manifest)

    androidTestImplementation(libs.junit.ext)
    androidTestImplementation(libs.espresso.core)
    androidTestImplementation(libs.androidx.test.rules)
    androidTestImplementation(libs.androidx.work.testing)
}
