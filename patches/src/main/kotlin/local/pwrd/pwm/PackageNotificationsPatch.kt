package local.pwrd.pwm

import app.morphe.patcher.Fingerprint
import app.morphe.patcher.patch.patch
import app.morphe.patcher.patch.resourceXml
import app.morphe.patcher.util.matchSingle
import app.morphe.patcher.util.returnEarly
import app.morphe.patcher.extensions.InstructionExtensions.addInstructions

private const val CALLBACK =
    $$"Lcom/wpsdk/global/core/IGlobalSdkAPICallback$ICommonCallBack;"

private val notificationPermissions = setOf(
    "android.permission.POST_NOTIFICATIONS",
    "android.permission.ACCESS_NOTIFICATION_POLICY",
    "com.google.android.c2dm.permission.RECEIVE",
)

private val notificationMetadata = mapOf(
    "firebase_messaging_auto_init_enabled" to "false",
)

private val notificationComponents = setOf(
    // Firebase Cloud Messaging
    "com.google.firebase.iid.FirebaseInstanceIdReceiver",
    "com.google.firebase.messaging.FirebaseMessagingService",

    // WPSDK
    "com.wpsdk.global.core.moudle.push.FMPushService",

    // Game notifications
    "com.wanmei.pwim.notification.AlarmReceiver",
    "com.wanmei.pwim.notification.AlarmService",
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

private fun returnPushDisabled(platform: String) {
    val query = Fingerprint(
        definingClass = platform,
        isStatic = true,
        returnType = "V",
        parameters = listOf(
            "Landroid/content/Context;",
            CALLBACK,
        ),
    ).matchSingle().method

    // callback?.onSuccess(false)
    query.addInstructions(
        0,
        """
            if-eqz p1, :done
            sget-object v0, Ljava/lang/Boolean;->FALSE:Ljava/lang/Boolean;
            invoke-interface {p1, v0}, $CALLBACK->onSuccess(Ljava/lang/Object;)V
            :done
            return-void
        """,
    )
}

private fun rejectPushUpdate(platform: String) {
    val update = Fingerprint(
        definingClass = platform,
        isStatic = true,
        returnType = "V",
        parameters = listOf(
            "Landroid/content/Context;",
            "Z",
            CALLBACK,
        ),
        strings = listOf("preference_param_push_token"),
    ).matchSingle().method

    // callback?.onFail(-1, "Push notifications are disabled")
    update.addInstructions(
        0,
        """
            if-eqz p2, :done
            const/4 v0, -0x1
            const-string v1, "Push notifications are disabled"
            invoke-interface {p2, v0, v1}, $CALLBACK->onFail(ILjava/lang/String;)V
            :done
            return-void
        """,
    )
}

private fun rejectPushPermission(platform: String) {
    val request = Fingerprint(
        definingClass = platform,
        isStatic = true,
        returnType = "V",
        parameters = listOf(
            "Landroid/content/Context;",
            "Ljava/lang/String;",
            "Ljava/lang/String;",
            "Ljava/lang/String;",
            "I",
            "Z",
            "Lcom/wpsdk/global/core/net/observer/base/",
        ),
        strings = listOf("preference_permission_notification_reject"),
    ).matchSingle().method

    // observer?.onError(UnsupportedOperationException())
    request.addInstructions(
        0,
        """
            move-object/from16 v2, p6
            if-eqz v2, :done
            new-instance v0, Ljava/lang/UnsupportedOperationException;
            invoke-direct {v0}, Ljava/lang/UnsupportedOperationException;-><init>()V
            invoke-interface {v2, v0}, Lio/reactivex/Observer;->onError(Ljava/lang/Throwable;)V
            :done
            return-void
        """,
    )
}

val packageNotificationsPatch = patch(
    name = "Package Notifications",
    description = "Disables local and push notifications and automatic push token registration.",
    default = true,
) {
    compatibleWith(COMPATIBILITY_PWM)

    execute {
        val autoRegister = WpsdkAutoRegisterPush.matchSingle().method
        val platform = autoRegister.definingClass

        returnPushDisabled(platform)
        rejectPushUpdate(platform)
        rejectPushPermission(platform)

        autoRegister.returnEarly()

        resourceXml("AndroidManifest.xml").use { xml ->
            xml.root.removePermissions(notificationPermissions)

            val application = xml.elements("application").single()
            application.setMetadata(notificationMetadata)
            application.disableComponents(notificationComponents)
        }
    }
}
