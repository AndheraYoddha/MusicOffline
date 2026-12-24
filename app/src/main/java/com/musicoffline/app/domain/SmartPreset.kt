package com.musicoffline.app.domain

enum class SmartPreset(
    val id: String,
    val title: String,
    val subtitle: String,
    val ruleSummary: String,
    val accentHex: Long
) {
    WORKOUT(
        id = "preset_workout",
        title = "Workout",
        subtitle = "High energy, fast tempo",
        ruleSummary = "Energy ≥ 65% • BPM ≥ 115",
        accentHex = 0xFFFF6B6B
    ),
    CHILL_LATE_NIGHT(
        id = "preset_chill",
        title = "Chill / Late Night",
        subtitle = "Warm, mellow, slower grooves",
        ruleSummary = "Energy ≤ 45% • BPM ≤ 105 • Brightness ≤ 55%",
        accentHex = 0xFF7C9BFF
    ),
    FOCUS_FLOW(
        id = "preset_focus",
        title = "Focus / Flow",
        subtitle = "Steady energy, smooth dynamics",
        ruleSummary = "Energy 30–65% • Dynamics ≤ 55%",
        accentHex = 0xFF4EE1C1
    ),
    UPBEAT_DRIVE(
        id = "preset_upbeat",
        title = "Upbeat / Drive",
        subtitle = "Bright, energetic, cruising pace",
        ruleSummary = "Brightness ≥ 55% • Energy ≥ 55% • BPM ≥ 100",
        accentHex = 0xFFFFB86C
    ),
    FRESH_DISCOVERY(
        id = "preset_fresh",
        title = "Fresh Discovery",
        subtitle = "Least-played songs mixed for variety",
        ruleSummary = "Plays ≤ 1 • Ordered by variety",
        accentHex = 0xFFC792EA
    );

    companion object {
        fun fromId(id: String): SmartPreset? = entries.firstOrNull { it.id == id }
    }
}
