package local.pwrd.pwm

import app.morphe.patcher.opcode
import app.morphe.patcher.string
import app.morphe.patcher.methodCall
import app.morphe.patcher.Match
import app.morphe.patcher.Fingerprint
import app.morphe.patcher.patch.patch
import app.morphe.patcher.patch.resourceXml
import app.morphe.patcher.util.matchSingle
import app.morphe.patcher.util.returnEarly
import app.morphe.patcher.InstructionLocation.MatchAfterImmediately
import app.morphe.patcher.extensions.InstructionExtensions.removeInstruction
import app.morphe.patcher.extensions.InstructionExtensions.replaceInstruction
import com.android.tools.smali.dexlib2.iface.instruction.OneRegisterInstruction
import com.android.tools.smali.dexlib2.iface.instruction.ReferenceInstruction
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

    // Game notifications
    "com.wanmei.pwim.notification.AlarmReceiver",
    "com.wanmei.pwim.notification.AlarmService",

    // Naver Jackpot
    "com.navercorp.nng.android.core.jackpot.JackpotLogCollectJobService",
)

private val dfgaTelemetryMethods = setOf(
    "initAppInfo",
    "setApplication",
    "onRestart",
    "updateDfgaConfig",
    "uploadEvent",
    "uploadEventWithoutTaskId",
    "uploadNetCorrect",
    "uploadNetCorrectWithoutTaskId",
    "uploadNetError",
    "uploadNetErrorWithoutTaskId",
    "gameLoginError",
    "gameUpdateError",
    "enterGameScene",
    "exitGameScene",
)

private val sdkTelemetryMethods = setOf(
    "sdkTrackEvent",
    "trackEventAD",
    "trackGameGetServerListEvent",
    "trackGameResDecEvent",
    "trackGameResReqEvent",
    "trackGameUpdateAssetEvent",
)

private object AdvertiseManagerIsLibraryAvailable : Fingerprint(
    definingClass = "Lcom/wpsdk/global/ad/AdvertiseManager;",
    parameters = listOf("I"),
    returnType = "Z",
    strings = listOf("ad library not found:"),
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

private object WpsdkAutoRegisterPush : Fingerprint(
    returnType = "V",
    parameters = listOf(
        "Landroid/content/Context;",
        "Ljava/lang/String;",
        "Ljava/lang/String;",
        "Ljava/lang/String;",
        "I",
    ),
    strings = listOf(
        "preference_param_settings_push_state",
        "preference_param_show_push_terms",
        "preference_param_push_terms",
    ),
    custom = { method, _ ->
        method.definingClass.startsWith("Lcom/wpsdk/")
    },
)

private object NaverJackpotDispatchLogs : Fingerprint(
    returnType = "V",
    strings = listOf(
        "events",
        "sendType",
        "jackpotLogSender",
    ),
    custom = { method, _ ->
        method.definingClass.startsWith(
            "Lcom/navercorp/nng/android/core/jackpot/",
        )
    },
)

private object AppsFlyerIdLookup : Fingerprint(
    parameters = listOf("Landroid/content/Context;"),
    returnType = "Ljava/lang/String;",
    filters = listOf(
        methodCall(
            definingClass = "Lcom/appsflyer/AppsFlyerLib;",
            name = "getAppsFlyerUID",
        ),
    ),
    custom = { method, _ ->
        method.definingClass.startsWith("Lcom/wpsdk/global/ad/")
    },
)

private object AdvertisingIdLookup : Fingerprint(
    parameters = listOf("Landroid/content/Context;"),
    returnType = "Ljava/lang/String;",
    filters = listOf(
        methodCall(name = "getAdvertisingIdInfo"),
    ),
    custom = { method, _ ->
        method.definingClass.startsWith(
            "Lcom/wpsdk/global/core/moudle/adid/",
        )
    },
)

private object HttpDiagnostics : Fingerprint(
    name = "intercept",
    strings = listOf(
        "------request log------",
        "------response log------",
    ),
    custom = { method, _ ->
        method.definingClass.startsWith("Lcom/wpsdk/global/base/net/")
    },
)

private fun disableTelemetryMethods(
    owner: String,
    names: Set<String>,
) {
    val matches = Fingerprint(
        definingClass = owner,
        returnType = "V",
        custom = { method, _ -> method.name in names },
    ).matchAll()

    check(matches.map { it.method.name }.toSet() == names)
    matches.forEach { it.method.returnEarly() }
}

private fun disableCachedIdentifier(key: String) {
    val matches = Fingerprint(
        filters = listOf(
            string(key),
            methodCall(
                parameters = listOf(
                    "Landroid/content/Context;",
                    "Ljava/lang/String;",
                ),
                returnType = "Ljava/lang/String;",
                opcode = Opcode.INVOKE_STATIC,
                location = MatchAfterImmediately(),
            ),
            opcode(
                Opcode.MOVE_RESULT_OBJECT,
                location = MatchAfterImmediately(),
            ),
        ),
        custom = { method, _ ->
            method.definingClass.startsWith("Lcom/wpsdk/global/core/")
        },
    ).matchAll()

    for (match in matches) {
        val (_, call, result) = match.instructionMatches
        val register = result.getInstruction<OneRegisterInstruction>().registerA

        match.method.replaceInstruction(
            result.index,
            "const-string v$register, \"\"",
        )

        match.method.removeInstruction(call.index)
    }
}

private fun removeHttpLogging(loggers: List<Match>) {
    val interceptor = HttpDiagnostics.matchSingle().method
    val targets = loggers.map { it.method.toString() }.toSet()

    val calls = interceptor.implementation!!.instructions
        .mapIndexedNotNull { index, instruction ->
            if (
                instruction.opcode == Opcode.INVOKE_STATIC &&
                (instruction as ReferenceInstruction)
                    .reference.toString() in targets
            ) index else null
        }

    check(calls.size == 4)

    calls.asReversed().forEach {
        interceptor.removeInstruction(it)
    }
}

val wpsdkTelemetryPatch = patch(
    name = "WPSDK Telemetry",
    description = "Disables WPSDK advertising, attribution, device analytics and crash reporting.",
    default = true,
) {
    compatibleWith(COMPATIBILITY_PWM)

    execute {
        AdvertiseManagerIsLibraryAvailable.matchSingle().method.returnEarly(false)
        GlobalSdkInit.matchSingle().removeMatchedInstructions()
        WpsdkAutoRegisterPush.matchSingle().method.returnEarly()

        val loggers = WpsdkCrashlyticsLog.matchAll()
        removeHttpLogging(loggers)
        loggers.forEach(Match::removeMatchedInstructions)

        NaverJackpotDispatchLogs.matchSingle().method.returnEarly()
        AppsFlyerIdLookup.matchSingle().method.returnEarly("")
        AdvertisingIdLookup.matchAll().forEach {
            it.method.returnEarly("")
        }

        disableTelemetryMethods(
            "Lcom/wpsdk/dfga/sdk/DfgaPlatform;",
            dfgaTelemetryMethods,
        )

        disableTelemetryMethods(
            "Lcom/wpsdk/global/core/GlobalSDKPlatform;",
            sdkTelemetryMethods,
        )

        disableCachedIdentifier("preference_param_advertising_id")
        disableCachedIdentifier("preference_param_appsflyer_id")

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
