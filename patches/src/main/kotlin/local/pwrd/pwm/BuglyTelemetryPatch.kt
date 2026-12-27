package local.pwrd.pwm

import app.morphe.patcher.patch.patch

private val buglyTelemetryMethods = setOf(
    "initCrashReport",
    "postException",
    "postUnityException",
)

val buglyTelemetryPatch = patch(
    name = "Bugly Telemetry",
    description = "Disables Bugly crash reporting and exception tracking.",
    default = true,
) {
    compatibleWith(COMPATIBILITY_PWM)

    execute {
        disableVoidMethods(
            "Lcom/tencent/bugly/agent/GameAgent;",
            buglyTelemetryMethods,
        )
    }
}
