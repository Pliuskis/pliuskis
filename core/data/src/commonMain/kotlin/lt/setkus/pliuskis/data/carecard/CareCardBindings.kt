package lt.setkus.pliuskis.data.carecard

import io.ktor.client.HttpClient
import lt.setkus.pliuskis.core.carecard.CareCardRepository
import org.koin.core.module.Module
import org.koin.core.scope.Scope

internal fun Module.careCardBindings(
    http: () -> HttpClient,
    openCopies: Scope.() -> CareCardCopies,
) {
    single { openCopies() }
    single<CareCardRepository> {
        CopyKeepingCareCardRepository(
            api = CareCardApi(settings = get(), http = http(), tokenStore = get(), authenticator = get()),
            copies = get(),
            clock = get(),
        )
    }
}
