package lt.setkus.pliuskis.data.carecard

import io.ktor.client.HttpClient
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import lt.setkus.pliuskis.core.carecard.CareCardAnswerApi
import lt.setkus.pliuskis.core.carecard.CareCardAnswerSender
import lt.setkus.pliuskis.core.carecard.CareCardAnswerStore
import org.koin.core.module.Module
import org.koin.core.scope.Scope
import org.koin.dsl.onClose

internal fun Module.careCardAnswerBindings(
    http: () -> HttpClient,
    openStore: Scope.() -> CareCardAnswerStore,
) {
    single { openStore() }
    single<CareCardAnswerApi> {
        CareCardAnswerApiSender(settings = get(), http = http(), tokenStore = get(), authenticator = get())
    }
    single {
        CareCardAnswerSender(
            store = get(),
            api = get(),
            connectivity = get(),
            clock = get(),
            scope = CoroutineScope(SupervisorJob() + Dispatchers.Default),
        )
    } onClose { sender -> sender?.stop() }
}
