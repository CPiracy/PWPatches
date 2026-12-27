package local.pwrd.pwm

import app.morphe.patcher.patch.patch
import app.morphe.patcher.patch.resourceXml

private val excludedPermissions = setOf(
    // Advertising and attribution
    "android.permission.ACCESS_ADSERVICES_ATTRIBUTION",
    "android.permission.ACCESS_ADSERVICES_AD_ID",
    "android.permission.ACCESS_ADSERVICES_CUSTOM_AUDIENCE",
    "android.permission.ACCESS_ADSERVICES_TOPICS",
    "com.google.android.gms.permission.AD_ID",

    // Google Play and Google Services
    "com.android.vending.BILLING",
    "com.google.android.finsky.permission.BIND_GET_INSTALL_REFERRER_SERVICE",
    "com.google.android.providers.gsf.permission.READ_GSERVICES",

    // Third-party app stores
    "com.samsung.android.mapsagent.permission.READ_APP_INFO",
    "com.huawei.appmarket.service.commondata.permission.GET_COMMON_DATA",

    // Boot startup
    "android.permission.RECEIVE_BOOT_COMPLETED",

    // Media permissions with obsolete SDK constraints in Global 252
    "android.permission.READ_MEDIA_IMAGES",
    "android.permission.ACCESS_MEDIA_LOCATION",
)

val packagePermissionsPatch = patch(
    name = "Package Permissions",
    description = "Removes unnecessary application permissions.",
    default = true,
) {
    compatibleWith(COMPATIBILITY_PWM)

    execute {
        resourceXml("AndroidManifest.xml").use { xml ->
            xml.root.removePermissions(excludedPermissions)
        }
    }
}
