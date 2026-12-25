package lt.setkus.pliuskis.shared

import lt.setkus.pliuskis.core.wrongplant.WrongPlantReport
import lt.setkus.pliuskis.core.wrongplant.WrongPlantReportSender

class ScriptedReportSender(
    private val failing: Boolean = false,
) : WrongPlantReportSender {
    private val recorded = mutableListOf<WrongPlantReport>()

    val reports: List<WrongPlantReport> get() = recorded.toList()

    override suspend fun send(report: WrongPlantReport) {
        recorded += report
        check(!failing) { "Scripted report failure" }
    }
}
