package lt.setkus.pliuskis

import android.app.Application
import androidx.work.Configuration
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.launch
import lt.setkus.feature.control.controlModule
import lt.setkus.pliuskis.analytics.analyticsSettingsModule
import lt.setkus.pliuskis.broker.brokerModule
import lt.setkus.pliuskis.core.analytics.AnalyticsSink
import lt.setkus.pliuskis.core.di.coreModule
import lt.setkus.pliuskis.core.scan.KeptScanState
import lt.setkus.pliuskis.core.scan.KeptScanStore
import lt.setkus.pliuskis.data.di.androidDataModule
import lt.setkus.pliuskis.data.di.dataModule
import lt.setkus.pliuskis.data.integrity.PlayIntegrityProof
import lt.setkus.pliuskis.feature.camera.cameraModule
import lt.setkus.pliuskis.feature.devices.devicesModule
import lt.setkus.pliuskis.feature.plants.plantsModule
import lt.setkus.pliuskis.feature.scan.scanModule
import lt.setkus.pliuskis.feature.signin.signInModule
import lt.setkus.pliuskis.main.mainModule
import lt.setkus.pliuskis.notification.notificationModule
import lt.setkus.pliuskis.scan.scanSettingsModule
import lt.setkus.pliuskis.signin.signInSettingsModule
import lt.setkus.pliuskis.work.KeptScanWork
import org.koin.android.ext.koin.androidContext
import org.koin.android.ext.koin.androidLogger
import org.koin.core.context.startKoin
import timber.log.Timber
import timber.log.Timber.DebugTree

class MyApplication :
    Application(),
    Configuration.Provider {
    override val workManagerConfiguration: Configuration
        get() = Configuration.Builder().build()

    override fun onCreate() {
        super.onCreate()
        Timber.plant(DebugTree())

        val koin =
            startKoin {
                androidLogger()
                androidContext(this@MyApplication)
                modules(
                    brokerModule,
                    signInSettingsModule,
                    analyticsSettingsModule,
                    scanSettingsModule,
                    dataModule,
                    androidDataModule,
                    coreModule,
                    mainModule,
                    signInModule,
                    devicesModule,
                    controlModule,
                    cameraModule,
                    scanModule,
                    plantsModule,
                    notificationModule,
                )
            }.koin
        koin.get<AnalyticsSink>()
        scheduleWaitingScans(koin.get())
        warmUpIntegrity(koin.get())
        startCareCardAnswerSender(koin)
    }

    private fun warmUpIntegrity(proof: PlayIntegrityProof) {
        CoroutineScope(SupervisorJob() + Dispatchers.IO).launch { proof.warmUp() }
    }

    private fun scheduleWaitingScans(keptScans: KeptScanStore) {
        CoroutineScope(SupervisorJob() + Dispatchers.IO).launch {
            if (keptScans.all().any { it.state == KeptScanState.Waiting }) KeptScanWork.schedule(this@MyApplication)
        }
    }
}
