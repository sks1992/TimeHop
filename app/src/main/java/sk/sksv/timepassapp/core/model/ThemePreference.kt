package sk.sksv.timepassapp.core.model

/** User-selected appearance mode persisted via DataStore. */
enum class ThemePreference(val label: String) {
    SYSTEM("System"),
    LIGHT("Light"),
    DARK("Dark"),
    ;

    companion object {
        fun fromStoredValue(raw: String?): ThemePreference = entries.firstOrNull {
            it.name.equals(raw?.trim(), ignoreCase = true)
        } ?: SYSTEM
    }
}
