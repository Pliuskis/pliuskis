package lt.setkus.pliuskis.data.wrongplant

import io.ktor.client.HttpClient
import lt.setkus.pliuskis.core.auth.Authenticator
import lt.setkus.pliuskis.core.auth.TokenStore
import lt.setkus.pliuskis.core.scan.IdentificationProvider
import lt.setkus.pliuskis.core.wrongplant.ReportedPlant
import lt.setkus.pliuskis.core.wrongplant.SendWrongPlantReportUseCase
import lt.setkus.pliuskis.core.wrongplant.WrongPlantReport
import lt.setkus.pliuskis.core.wrongplant.WrongPlantReportSender
import lt.setkus.pliuskis.data.scan.FakeScanBackend
import lt.setkus.pliuskis.data.scan.testScanApiSettings

val MONSTERA = ReportedPlant(speciesId = "monstera-deliciosa", latinName = "Monstera deliciosa")
val RHAPHIDOPHORA = ReportedPlant(speciesId = "rhaphidophora-tetrasperma", latinName = "Rhaphidophora tetrasperma")
val THAUMATOPHYLLUM =
    ReportedPlant(speciesId = "thaumatophyllum-bipinnatifidum", latinName = "Thaumatophyllum bipinnatifidum")
val EPIPREMNUM = ReportedPlant(speciesId = "epipremnum-aureum", latinName = "Epipremnum aureum")

val PHOTO_1 = byteArrayOf(0xFF.toByte(), 0xD8.toByte(), 0xFF.toByte(), 0xE0.toByte(), 0x01)
val PHOTO_2 = byteArrayOf(0xFF.toByte(), 0xD8.toByte(), 0xFF.toByte(), 0xE1.toByte(), 0x02, 0x03)

fun plainReport(provider: IdentificationProvider) =
    WrongPlantReport(
        scanId = "scan-1",
        provider = provider,
        suggestions = listOf(MONSTERA),
        correction = null,
        keepPhotos = false,
        photos = emptyList(),
    )

fun testWrongPlantSender(
    backend: FakeScanBackend,
    tokenStore: TokenStore,
    authenticator: Authenticator? = null,
    http: HttpClient = HttpClient(backend.engine),
): WrongPlantReportSender =
    WrongPlantReportApiSender(
        settings = testScanApiSettings(),
        http = http,
        tokenStore = tokenStore,
        now = backend.clock::now,
        authenticator = authenticator,
    )

fun testSendUseCase(
    backend: FakeScanBackend,
    tokenStore: TokenStore,
    authenticator: Authenticator? = null,
    http: HttpClient = HttpClient(backend.engine),
): SendWrongPlantReportUseCase =
    SendWrongPlantReportUseCase(testWrongPlantSender(backend, tokenStore, authenticator, http))
