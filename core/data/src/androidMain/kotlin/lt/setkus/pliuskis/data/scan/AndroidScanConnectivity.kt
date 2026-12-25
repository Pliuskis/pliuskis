package lt.setkus.pliuskis.data.scan

import android.content.Context
import android.net.ConnectivityManager
import android.net.NetworkCapabilities
import androidx.core.content.getSystemService
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.onStart
import lt.setkus.pliuskis.core.scan.ScanConnectivity
import lt.setkus.pliuskis.data.util.NetworkConnectivity

class AndroidScanConnectivity(
    private val context: Context,
    network: NetworkConnectivity,
) : ScanConnectivity {
    override val isOnline: Flow<Boolean> =
        network.isOnline
            .onStart { emit(onlineNow()) }
            .distinctUntilChanged()

    private fun onlineNow(): Boolean {
        val manager = context.getSystemService<ConnectivityManager>()
        val capabilities = manager?.getNetworkCapabilities(manager.activeNetwork)
        return capabilities?.hasCapability(NetworkCapabilities.NET_CAPABILITY_INTERNET) == true
    }
}
