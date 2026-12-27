package sk.sksv.timepassapp.core.telemetry.data

import android.os.Bundle
import com.google.firebase.analytics.FirebaseAnalytics
import com.google.firebase.crashlytics.FirebaseCrashlytics
import sk.sksv.timepassapp.core.telemetry.domain.TelemetryTracker
import javax.inject.Inject
import javax.inject.Singleton

/** Firebase Crashlytics + Analytics implementation of [TelemetryTracker]. */
@Singleton
class FirebaseTelemetryTracker @Inject constructor(
    private val crashlytics: FirebaseCrashlytics,
    private val analytics: FirebaseAnalytics,
) : TelemetryTracker {

    init {
        crashlytics.isCrashlyticsCollectionEnabled = true
    }

    override fun setUserId(uid: String?) {
        val cleanUid = uid?.trim()?.takeIf { it.isNotEmpty() }
        crashlytics.setUserId(cleanUid.orEmpty())
        analytics.setUserId(cleanUid)
    }

    override fun logScreenView(screenName: String) {
        val sanitizedScreen = screenName
            .substringBefore('?')
            .substringBefore('/')
            .trim()
            .take(MAX_PARAM_VALUE_LENGTH)
        if (sanitizedScreen.isEmpty()) return

        val bundle = Bundle().apply {
            putString(FirebaseAnalytics.Param.SCREEN_NAME, sanitizedScreen)
        }
        analytics.logEvent(FirebaseAnalytics.Event.SCREEN_VIEW, bundle)
        crashlytics.log("screen:$sanitizedScreen")
    }

    override fun logEvent(name: String, params: Map<String, String>) {
        val cleanName = name.trim().replace(Regex("[^A-Za-z0-9_]"), "_").take(MAX_EVENT_NAME_LENGTH)
        if (cleanName.isEmpty()) return

        val bundle = Bundle()
        params.entries
            .filter { (key, _) -> key.lowercase() !in BLOCKED_PII_KEYS }
            .take(MAX_EVENT_PARAMS)
            .forEach { (key, value) ->
                val cleanKey = key.trim().replace(Regex("[^A-Za-z0-9_]"), "_").take(MAX_EVENT_NAME_LENGTH)
                if (cleanKey.isNotEmpty()) {
                    bundle.putString(cleanKey, value.trim().take(MAX_PARAM_VALUE_LENGTH))
                }
            }

        analytics.logEvent(cleanName, bundle)
    }

    override fun recordNonFatal(throwable: Throwable, context: String) {
        if (context.isNotBlank()) {
            crashlytics.log(context.trim().take(MAX_CONTEXT_LOG_LENGTH))
        }
        crashlytics.recordException(throwable)
    }

    private companion object {
        val BLOCKED_PII_KEYS = setOf("email", "password", "token", "caption", "comment", "message", "bio")
        const val MAX_EVENT_NAME_LENGTH = 40
        const val MAX_PARAM_VALUE_LENGTH = 100
        const val MAX_EVENT_PARAMS = 10
        const val MAX_CONTEXT_LOG_LENGTH = 200
    }
}
