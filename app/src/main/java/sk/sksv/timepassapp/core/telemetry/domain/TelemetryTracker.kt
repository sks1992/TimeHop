package sk.sksv.timepassapp.core.telemetry.domain

/** Privacy-safe abstraction for crash reporting and non-PII screen/action analytics. */
interface TelemetryTracker {
    fun setUserId(uid: String?)

    fun logScreenView(screenName: String)

    fun logEvent(name: String, params: Map<String, String> = emptyMap())

    fun recordNonFatal(throwable: Throwable, context: String = "")
}
