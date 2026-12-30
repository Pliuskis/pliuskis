package lt.setkus.pliuskis.plants

import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.withTimeout
import lt.setkus.pliuskis.core.auth.DeleteAccountUseCase
import lt.setkus.pliuskis.core.auth.TokenStore
import lt.setkus.pliuskis.core.plants.NewPlant
import lt.setkus.pliuskis.core.plants.ObservePlantsUseCase
import lt.setkus.pliuskis.core.plants.Plant
import lt.setkus.pliuskis.core.plants.ReadPlantPhotoUseCase
import lt.setkus.pliuskis.core.plants.SavePlantUseCase
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.koin.core.context.GlobalContext
import java.io.File

private const val WAIT_MILLIS = 20_000L

private fun ByteArray.containsBytes(part: ByteArray): Boolean =
    (0..size - part.size).any { start -> part.indices.all { this[start + it] == part[it] } }

@RunWith(AndroidJUnit4::class)
class Story1PlantGraphTest {
    private val context = InstrumentationRegistry.getInstrumentation().targetContext
    private val koin = GlobalContext.get()
    private val marker = "Probe-${System.nanoTime()}"
    private val photo = byteArrayOf(0xFF.toByte(), 0xD8.toByte()) + marker.reversed().encodeToByteArray()

    @After
    fun tearDown() = runBlocking { koin.get<TokenStore>().clear() }

    private fun newPlant() =
        NewPlant(
            speciesId = "monstera-deliciosa",
            commonName = "Monstera",
            latinName = "Monstera deliciosa",
            basicCareOnly = false,
            nickname = marker,
            room = "Kitchen",
            photo = photo,
        )

    private suspend fun plants(): List<Plant> =
        withTimeout(WAIT_MILLIS) {
            checkNotNull(koin.get<ObservePlantsUseCase>()(Unit).first().getOrNull())
        }

    private suspend fun save() {
        val result = withTimeout(WAIT_MILLIS) { koin.get<SavePlantUseCase>()(newPlant()).first() }
        assertTrue("Save failed: $result", result.isRight())
    }

    private fun appFiles(): List<File> =
        (listOfNotNull(context.dataDir, context.getExternalFilesDir(null), context.externalCacheDir))
            .flatMap { root -> root.walkTopDown().filter { it.isFile }.toList() }

    @Test
    fun testStory1_theAppGraphStoresPlantsAndPhotosUnderTheNoBackupFolderOnly() =
        runBlocking {
            koin.get<TokenStore>().save(tokensFor(marker))

            save()

            val contents = appFiles().associateWith { runCatching { it.readBytes() }.getOrDefault(ByteArray(0)) }
            val photoFiles = contents.filterValues { it.containsBytes(photo) }.keys
            val textFiles = contents.filterValues { it.containsBytes(marker.encodeToByteArray()) }.keys
            assertTrue("No photo file found", photoFiles.isNotEmpty())
            assertTrue("No stored plant data found", textFiles.isNotEmpty())
            val noBackup = context.noBackupFilesDir.canonicalPath + File.separator
            val outside = (photoFiles + textFiles).map { it.canonicalPath }.filterNot { it.startsWith(noBackup) }
            assertEquals(emptyList<String>(), outside)
        }

    @Test
    fun testStory1_theAppSessionEndKeepsThePlant() =
        runBlocking {
            val session = koin.get<TokenStore>()
            session.save(tokensFor(marker))
            save()

            session.clear()
            assertEquals(emptyList<Plant>(), plants())
            session.save(tokensFor(marker))

            assertEquals(listOf(marker), plants().map { it.nickname })
        }

    @Test
    fun testStory1_theAppGraphReadsAPlantPhoto() =
        runBlocking {
            koin.get<TokenStore>().save(tokensFor(marker))
            save()

            val result = withTimeout(WAIT_MILLIS) { koin.get<ReadPlantPhotoUseCase>()(plants().single().id).first() }

            assertEquals(photo.toList(), result.getOrNull()?.toList())
        }

    @Test
    fun testStory1_theAppGraphResolvesAccountDeletion() {
        assertNotNull(koin.get<DeleteAccountUseCase>())
    }
}
