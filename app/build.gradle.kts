import com.android.build.api.artifact.SingleArtifact
import java.io.StringReader
import java.util.Properties

plugins {
    alias(libs.plugins.pliuskis.android.application.compose)
    alias(libs.plugins.pliuskis.android.application)
    alias(libs.plugins.secrets)
    alias(libs.plugins.pliuskis.android.code.quality)
}

// The version name both apps share, defined once in version.properties (iOS reads it as MARKETING_VERSION)
val versionFile = rootProject.layout.projectDirectory.file("version.properties")
val versionProperties = Properties().apply {
    load(StringReader(providers.fileContents(versionFile).asText.get()))
}

/*
 * The scheme of the sign-in redirect URI, for the intent filter of SignInRedirectActivity (AndroidManifest.xml). Each
 * build type reads its own stack's redirect URI from the secrets files, as the secrets plugin does: debug the dev
 * stack's DEBUG_COGNITO_REDIRECT_URI, release the prod stack's COGNITO_REDIRECT_URI.
 */
val secretsProperties = Properties().apply {
    listOf("default.secrets.properties", "secrets.properties")
        .map { rootProject.layout.projectDirectory.file(it) }
        .filter { it.asFile.exists() }
        .forEach { load(StringReader(providers.fileContents(it).asText.get())) }
}

fun redirectScheme(key: String): String {
    val redirectUri = checkNotNull(secretsProperties.getProperty(key)) { "$key is missing in the secrets files" }
    return redirectUri.trim().removeSurrounding("\"").substringBefore("://")
}

android {
    namespace = "lt.setkus.pliuskis"
    // brokerModule reads the broker and Cognito settings from BuildConfig (filled by the secrets plugin)
    buildFeatures.buildConfig = true

    defaultConfig {
        applicationId = "lt.setkus.pliuskis"
        versionCode = 1
        versionName = checkNotNull(versionProperties.getProperty("VERSION_NAME")) {
            "VERSION_NAME is missing in version.properties"
        }

        testInstrumentationRunner = "androidx.test.runner.AndroidJUnitRunner"
    }

    buildTypes {
        debug {
            manifestPlaceholders["signInRedirectScheme"] = redirectScheme("DEBUG_COGNITO_REDIRECT_URI")
        }
        release {
            manifestPlaceholders["signInRedirectScheme"] = redirectScheme("COGNITO_REDIRECT_URI")
            isMinifyEnabled = false
            proguardFiles(
                getDefaultProguardFile("proguard-android-optimize.txt"),
                "proguard-rules.pro"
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

/**
 * The app ships no client certificate: both builds connect without one (debug: the LAN broker; release: AWS IoT with
 * the signed-in user's Cognito identity). An old local copy of the revoked shared certificate (a .p12 file in an asset
 * folder of `app` or of a library module, e.g. src/main/assets/legacy-keystore.p12) would go into the APK. This task
 * sits between the merged assets and the APK: it fails the build, naming the file, while a .p12 asset is there, and
 * otherwise passes the assets on unchanged.
 */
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
        val certificates = assets.walkTopDown()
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
        variant.artifacts.use(check)
            .wiredWithDirectories(CheckNoClientCertificate::mergedAssets, CheckNoClientCertificate::checkedAssets)
            .toTransform(SingleArtifact.ASSETS)
    }
}

dependencies {
    implementation(projects.feature.devices)
    implementation(projects.feature.control)
    implementation(projects.feature.signin)
    implementation(projects.feature.welcome)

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
    // Android Studio Preview support
    implementation(libs.androidx.compose.ui.tooling.preview)
    debugImplementation(libs.androidx.compose.ui.tooling)
    // Optional - Integration with activities
    implementation(libs.androidx.activity.compose)
    implementation(libs.androidx.core.splashscreen)
    // Optional - Integration with ViewModels
    implementation(libs.androidx.lifecycle.viewmodel.compose)
    implementation(libs.androidx.compose.runtime.livedata)

    // Android
    implementation(libs.androidx.appcompat)
    implementation(libs.android.material)

    // Unit tests
    testImplementation(libs.kotest.runner.junit5)
    testImplementation(libs.kotest.assertions.core)

    androidTestImplementation(libs.androidx.compose.ui.test.junit)
    // The Compose rule's ComponentActivity must be in the app's own (debug) manifest: app tests run in the app process.
    debugImplementation(libs.androidx.compose.ui.test.manifest)

    // Espresso tests
    androidTestImplementation(libs.junit.ext)
    androidTestImplementation(libs.espresso.core)
}
