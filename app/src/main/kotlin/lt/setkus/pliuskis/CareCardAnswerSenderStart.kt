package lt.setkus.pliuskis

import lt.setkus.pliuskis.core.carecard.CareCardAnswerSender
import org.koin.core.Koin

internal fun startCareCardAnswerSender(koin: Koin) {
    koin.get<CareCardAnswerSender>().start()
}
