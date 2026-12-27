package sk.sksv.timepassapp.core.telemetry

import sk.sksv.timepassapp.core.telemetry.domain.TelemetryTracker

class FakeTelemetryTracker : TelemetryTracker {
    var activeUserId: String? = null
    val screenViews = mutableListOf<String>()
    val loggedEvents = mutableListOf<Pair<String, Map<String, String>>>()
    val recordedNonFatals = mutableListOf<Pair<Throwable, String>>()

    override fun setUserId(uid: String?) {
        activeUserId = uid
    }

    override fun logScreenView(screenName: String) {
        screenViews += screenName
    }

    override fun logEvent(name: String, params: Map<String, String>) {
        loggedEvents += name to params
    }

    override fun recordNonFatal(throwable: Throwable, context: String) {
        recordedNonFatals += throwable to context
    }
}
