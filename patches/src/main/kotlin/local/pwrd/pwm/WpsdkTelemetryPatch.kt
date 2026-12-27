package local.pwrd.pwm

import app.morphe.patcher.opcode
import app.morphe.patcher.string
import app.morphe.patcher.methodCall
import app.morphe.patcher.Match
import app.morphe.patcher.Fingerprint
import app.morphe.patcher.InstructionLocation.MatchAfterImmediately
import app.morphe.patcher.patch.patch
import app.morphe.patcher.patch.resourceXml
import app.morphe.patcher.util.matchSingle
import app.morphe.patcher.util.returnEarly
import com.android.tools.smali.dexlib2.Opcode


private const val CRASHLYTICS =
    "Lcom/google/firebase/crashlytics/FirebaseCrashlytics;"

private const val CRASHLYTICS_COMPONENT_PREFIX =
    "com.google.firebase.components:com.google.firebase.crashlytics."

private val wpsdkComponents = setOf(
    // Adjust
    "com.adjust.sdk.SystemLifecycleContentProvider",

    // AppsFlyer
    "com.appsflyer.MultipleInstallBroadcastReceiver",
    "com.appsflyer.xiaomi_referrer.XiaomiReferrerInitProvider",
    "com.appsflyer.huawei_referrer.HuaweiReferrerInitProvider",
    "com.appsflyer.samsung_referrer.SamsungReferrerInitProvider",

    // WPSDK
    "com.wpsdk.log.InitPersistentLogProvider",
    "com.wpsdk.global.core.moudle.push.FMPushService",
    "com.wpsdk.global.core.moudle.record.RoleLoginRecordReceiver",
)

private object AdvertiseManagerIsLibraryAvailable : Fingerprint(
    definingClass = "Lcom/wpsdk/global/ad/AdvertiseManager;",
    parameters = listOf("I"),
    returnType = "Z",
    strings = listOf("ad library not found:"),
)

private object DfgaPlatformInitAppInfo : Fingerprint(
    definingClass = "Lcom/wpsdk/dfga/sdk/DfgaPlatform;",
    name = "initAppInfo",
    parameters = listOf(
        "Landroid/content/Context;",
        "Lcom/wpsdk/dfga/sdk/DfgaConfig;",
    ),
    returnType = "V",
)

private object DfgaPlatformSetApplication : Fingerprint(
    definingClass = "Lcom/wpsdk/dfga/sdk/DfgaPlatform;",
    name = "setApplication",
    parameters = listOf("Landroid/app/Application;"),
    returnType = "V",
)

private object GlobalSdkInit : Fingerprint(
    definingClass = "Lcom/wpsdk/global/core/application/GlobalSdk;",
    name = "init",
    filters = listOf(
        methodCall(
            definingClass = CRASHLYTICS,
            name = "getInstance",
            opcode = Opcode.INVOKE_STATIC,
        ),
        opcode(
            Opcode.MOVE_RESULT_OBJECT,
            location = MatchAfterImmediately(),
        ),
        string(
            "sdk_version",
            location = MatchAfterImmediately(),
        ),
        opcode(
            Opcode.CONST_STRING,
            location = MatchAfterImmediately(),
        ),
        methodCall(
            definingClass = CRASHLYTICS,
            name = "setCustomKey",
            opcode = Opcode.INVOKE_VIRTUAL,
            location = MatchAfterImmediately(),
        ),
    ),
)

private object WpsdkCrashlyticsLog : Fingerprint(
    filters = listOf(
        methodCall(
            definingClass = CRASHLYTICS,
            name = "getInstance",
            opcode = Opcode.INVOKE_STATIC,
        ),
        opcode(
            Opcode.MOVE_RESULT_OBJECT,
            location = MatchAfterImmediately(),
        ),
        methodCall(
            definingClass = CRASHLYTICS,
            name = "log",
            opcode = Opcode.INVOKE_VIRTUAL,
            location = MatchAfterImmediately(),
        ),
    ),
    custom = { method, _ ->
        method.definingClass.startsWith("Lcom/wpsdk/")
    },
)

val wpsdkTelemetryPatch = patch(
    name = "WPSDK Telemetry",
    description = "Disables WPSDK advertising, attribution, device analytics and crash reporting.",
    default = true,
) {
    compatibleWith(COMPATIBILITY_PWM)

    execute {
        AdvertiseManagerIsLibraryAvailable.matchSingle().method.returnEarly(false)
        DfgaPlatformInitAppInfo.matchSingle().method.returnEarly()
        DfgaPlatformSetApplication.matchSingle().method.returnEarly()

        GlobalSdkInit.matchSingle().removeMatchedInstructions()
        WpsdkCrashlyticsLog.matchAll().forEach(Match::removeMatchedInstructions)

        resourceXml("AndroidManifest.xml").use { xml ->
            val application = xml.elements("application").single()
            application.disableComponents(wpsdkComponents)

            xml.elements("meta-data")
                .filter {
                    it.attribute("android:name")
                        ?.startsWith(CRASHLYTICS_COMPONENT_PREFIX) == true
                }
                .forEach { it.remove() }
        }
    }
}
