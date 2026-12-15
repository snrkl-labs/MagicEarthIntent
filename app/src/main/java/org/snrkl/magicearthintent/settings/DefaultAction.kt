package org.snrkl.magicearthintent.settings

/** Default Action ("When a place link opens"). Applies to Place links only. */
enum class DefaultAction {
    /** "Show the place". Default. */
    ShowPlace,

    /** "Start directions". */
    Directions,
}

/** Fallback Mode ("When a link has no coordinates"). Applies to Name Only links. */
enum class FallbackMode {
    /** "Show an alert". Default. */
    Alert,

    /** "Search Magic Earth by name". */
    NameSearch,
}
