package lt.setkus.pliuskis.data.plants

import io.kotest.matchers.nulls.shouldNotBeNull
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.test.runTest
import lt.setkus.pliuskis.core.auth.AppleAuthorization
import lt.setkus.pliuskis.core.auth.AppleTokenRevoker
import lt.setkus.pliuskis.core.auth.AuthProvider
import lt.setkus.pliuskis.core.auth.AuthTokens
import lt.setkus.pliuskis.core.auth.Authenticator
import lt.setkus.pliuskis.core.plants.NewPlant
import lt.setkus.pliuskis.core.plants.Plant
import lt.setkus.pliuskis.core.scan.ScanClock
import lt.setkus.pliuskis.data.aws.InMemoryTokenStore
import lt.setkus.pliuskis.data.aws.tokensOf
import kotlin.io.encoding.Base64
import kotlin.io.encoding.ExperimentalEncodingApi

internal const val ACCOUNT_A = "plant-account-a"
internal const val ACCOUNT_B = "plant-account-b"
internal const val SAVE_TIME = 1_700_000_000_000L

internal val PHOTO = byteArrayOf(0xFF.toByte(), 0xD8.toByte(), 0xFF.toByte(), 0xE0.toByte(), 11, 12, 13, 14, 15)
internal val OTHER_PHOTO = byteArrayOf(0xFF.toByte(), 0xD8.toByte(), 0xFF.toByte(), 0xE0.toByte(), 21, 22, 23)
internal val ORPHAN_PHOTO = byteArrayOf(0xFF.toByte(), 0xD8.toByte(), 0xFF.toByte(), 0xE0.toByte(), 31, 32, 33, 34)

@OptIn(ExperimentalEncodingApi::class)
private fun encoded(text: String): String =
    Base64.UrlSafe.withPadding(Base64.PaddingOption.ABSENT).encode(text.encodeToByteArray())

internal fun idTokenWithClaims(claims: String): String = "${encoded("""{"alg":"none"}""")}.${encoded(claims)}.sig"

internal fun tokensFor(
    sub: String,
    extraClaims: String = "",
): AuthTokens = tokensOf(idTokenWithClaims("""{"sub":"$sub"$extraClaims}"""))

internal fun appleTokensFor(sub: String): AuthTokens =
    tokensFor(sub, ""","identities":[{"providerName":"SignInWithApple"}]""")

internal val MONSTERA_PLANT =
    NewPlant(
        speciesId = "monstera-deliciosa",
        commonName = "Monstera",
        latinName = "Monstera deliciosa",
        basicCareOnly = false,
    )

internal suspend fun PlantStorage.photoOf(plant: Plant): ByteArray? = photo(plant.id).first().fold({ throw it }, { it })

internal suspend fun PlantStorage.comparable(plant: Plant): List<Any?> =
    listOf(
        plant.id,
        plant.speciesId,
        plant.commonName,
        plant.latinName,
        plant.basicCareOnly,
        plant.nickname,
        plant.room,
        photoOf(plant)?.toList(),
        plant.createdAtMillis,
        plant.updatedAtMillis,
    )

internal suspend fun PlantStorage.saved(plant: NewPlant): Plant = save(plant).first().getOrNull().shouldNotBeNull()

internal suspend fun PlantStorage.plants(): List<Plant> = observe(Unit).first().getOrNull().shouldNotBeNull()

internal class PlantClock(
    var now: Long = SAVE_TIME,
) : ScanClock {
    override fun nowMillis(): Long = now
}

internal class PlantRig(
    val folder: String,
) {
    val tokens = InMemoryTokenStore(tokensFor(ACCOUNT_A))
    val clock = PlantClock()
    private val opened = mutableListOf<PlantStorage>()

    fun open(fault: PlantFault? = null): PlantStorage =
        openPlantStorage(folder, tokens, clock, fault).also { opened += it }

    fun signIn(sub: String) = tokens.replaceWith(tokensFor(sub))

    fun filesHolding(photo: ByteArray): List<String> =
        plantFiles(folder).filter { readPlantFile(it)?.contentEquals(photo) == true }

    fun filesMentioning(text: String): List<String> =
        plantFiles(folder).filter { readPlantFile(it)?.containsBytes(text.encodeToByteArray()) == true }

    fun close() = opened.forEach { it.close() }
}

private fun ByteArray.containsBytes(part: ByteArray): Boolean =
    (0..size - part.size).any { start -> part.indices.all { this[start + it] == part[it] } }

internal fun plantTest(block: suspend PlantRig.() -> Unit) =
    runTest {
        val rig = PlantRig(newPlantFolder())
        try {
            rig.block()
        } finally {
            rig.close()
            deletePlantFolder(rig.folder)
        }
    }

internal open class PlantAuthenticator(
    private val onDelete: suspend () -> Unit = {},
    private val onRefresh: suspend () -> AuthTokens = { tokensFor(ACCOUNT_A) },
) : Authenticator {
    override suspend fun signIn(provider: AuthProvider): AuthTokens = tokensFor(ACCOUNT_A)

    override suspend fun refresh(refreshToken: String): AuthTokens = onRefresh()

    override suspend fun revoke(refreshToken: String) = Unit

    override suspend fun deleteUser(accessToken: String) = onDelete()
}

internal class PlantApple(
    private val onCode: suspend () -> String = { "code" },
) : AppleAuthorization,
    AppleTokenRevoker {
    override suspend fun authorizationCode(): String = onCode()

    override suspend fun revoke(
        authorizationCode: String,
        accessToken: String,
    ) = Unit
}
