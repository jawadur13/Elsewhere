package com.elsewhere.app.core

/** What the phone needs before Elsewhere can work. The first three are needed, the rest only help. */
enum class SetupStep(val needed: Boolean) {
    LOCATION(true), DEVELOPER_OPTIONS(true), MOCK_APP(true), NOTIFICATIONS(false), BATTERY(false), STABLE_MODE(false)
}

data class SetupStatus(
    val location: Boolean = false,
    val developerOptions: Boolean = false,
    val mockApp: Boolean = false,
    val notifications: Boolean = false,
    val battery: Boolean = false,
    val stableMode: Boolean = false,
) {
    fun isDone(step: SetupStep) = when (step) {
        SetupStep.LOCATION -> location
        SetupStep.DEVELOPER_OPTIONS -> developerOptions || mockApp // The mock app can only be picked in there.
        SetupStep.MOCK_APP -> mockApp
        SetupStep.NOTIFICATIONS -> notifications
        SetupStep.BATTERY -> battery
        SetupStep.STABLE_MODE -> stableMode
    }

    /** The needed step to do now, or null when everything needed is done. */
    val next get() = SetupStep.entries.firstOrNull { it.needed && !isDone(it) }
    val ready get() = next == null
}

fun isXiaomi(manufacturer: String) = manufacturer.lowercase() in setOf("xiaomi", "redmi", "poco")

fun developerOptionsHelp(manufacturer: String): String =
    if (isXiaomi(manufacturer)) "Open About phone and tap “OS version” 7 times. On older phones it’s called “MIUI version”. Then come back here."
    else "Open About phone, find “Build number” and tap it 7 times. On Samsung phones it’s under Software information. Then come back here."
