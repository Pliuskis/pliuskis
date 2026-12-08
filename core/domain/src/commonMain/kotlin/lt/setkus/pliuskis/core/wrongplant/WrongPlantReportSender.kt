package lt.setkus.pliuskis.core.wrongplant

interface WrongPlantReportSender {
    suspend fun send(report: WrongPlantReport)
}
