package lt.setkus.pliuskis.debug

import lt.setkus.pliuskis.core.wrongplant.WrongPlantReport
import lt.setkus.pliuskis.core.wrongplant.WrongPlantReportSender

internal class DebugReportSender : WrongPlantReportSender {
    override suspend fun send(report: WrongPlantReport) = Unit
}
