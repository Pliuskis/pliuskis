package lt.setkus.pliuskis

import android.app.Application
import androidx.test.runner.AndroidJUnitRunner
import androidx.work.Configuration
import androidx.work.testing.SynchronousExecutor
import androidx.work.testing.WorkManagerTestInitHelper
import lt.setkus.pliuskis.core.analytics.AnalyticsConsent
import lt.setkus.pliuskis.core.analytics.ConsentAnswer
import org.koin.core.context.GlobalContext

class PliuskisTestRunner : AndroidJUnitRunner() {
    override fun callApplicationOnCreate(app: Application) {
        WorkManagerTestInitHelper.initializeTestWorkManager(
            app,
            Configuration.Builder().setExecutor(SynchronousExecutor()).build(),
        )
        super.callApplicationOnCreate(app)
        GlobalContext.get().get<AnalyticsConsent>().set(ConsentAnswer.DENIED)
    }
}
