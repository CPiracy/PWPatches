package local.pwrd.pwm

import app.morphe.patcher.patch.patch
import app.morphe.patcher.patch.resourceXml

private val googleMetadata = mapOf(
    // Firebase
    "firebase_data_collection_default_enabled" to "false",
    "firebase_sessions_enabled" to "false",

    // Firebase Analytics
    "firebase_analytics_collection_deactivated" to "true",
    "firebase_analytics_collection_enabled" to "false",

    // Firebase Crashlytics
    "firebase_crashlytics_collection_enabled" to "false",

    // Firebase Cloud Messaging
    "firebase_messaging_auto_init_enabled" to "false",

    // Firebase Performance Monitoring
    "firebase_performance_collection_deactivated" to "true",
    "firebase_performance_collection_enabled" to "false",

    // Google Analytics
    "google_analytics_adid_collection_enabled" to "false",
    "google_analytics_ssaid_collection_enabled" to "false",
    "google_analytics_default_allow_analytics_storage" to "false",
    "google_analytics_default_allow_ad_storage" to "false",
    "google_analytics_default_allow_ad_user_data" to "false",
    "google_analytics_default_allow_ad_personalization_signals" to "false",
)

private val googleComponents = setOf(
    // Firebase Sessions
    "com.google.firebase.sessions.SessionLifecycleService",

    // Firebase Cloud Messaging
    "com.google.firebase.iid.FirebaseInstanceIdReceiver",
    "com.google.firebase.messaging.FirebaseMessagingService",

    // Google Analytics
    "com.google.android.gms.measurement.AppMeasurementReceiver",
    "com.google.android.gms.measurement.AppMeasurementService",
    "com.google.android.gms.measurement.AppMeasurementJobService",

    // Google DataTransport
    "com.google.android.datatransport.runtime.backends.TransportBackendDiscovery",
    "com.google.android.datatransport.runtime.scheduling.jobscheduling.JobInfoSchedulerService",
    "com.google.android.datatransport.runtime.scheduling.jobscheduling.AlarmManagerSchedulerBroadcastReceiver",
)

val googleTelemetryPatch = patch(
    name = "Google Telemetry",
    description = "Disables automatic data collection by Google Analytics and Firebase services.",
    default = true,
) {
    compatibleWith(COMPATIBILITY_PWM)

    execute {
        resourceXml("AndroidManifest.xml").use { xml ->
            val application = xml.elements("application").single()
            application.setMetadata(googleMetadata)
            application.disableComponents(googleComponents)
        }
    }
}
