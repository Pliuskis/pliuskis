package lt.setkus.pliuskis.shared

import lt.setkus.pliuskis.data.scan.ScanApiSettings
import platform.Foundation.NSBundle

private const val SCAN_API_URL_KEY = "ScanApiUrl"
private const val IDENTITY_POOL_ID_KEY = "CognitoIdentityPoolId"
private const val REGION_KEY = "AwsRegion"
private const val USER_POOL_ID_KEY = "CognitoUserPoolId"

internal fun scanApiSettingsFromInfoPlist(bundle: NSBundle = NSBundle.mainBundle): ScanApiSettings =
    ScanApiSettings(
        apiUrl = bundle.infoString(SCAN_API_URL_KEY),
        region = bundle.infoString(REGION_KEY),
        identityPoolId = bundle.infoString(IDENTITY_POOL_ID_KEY),
        userPoolId = bundle.infoString(USER_POOL_ID_KEY),
    )

private fun NSBundle.infoString(key: String): String = objectForInfoDictionaryKey(key) as? String ?: ""
