package com.cag.emergencyactionmessenger.data

data class EamContributor(
    val callsign: String,
    val eamNumber: Long?,
    val timestampMillis: Long,
    val statusValue: String  // "Red", "Yellow", "Green", "Green+"
)

data class CategorySummary(
    val label: String,
    val percentage: Float,          // 0.0–100.0
    val aggregateLabel: String,     // "RED", "ORANGE", "YELLOW", "GREEN", "GREEN+"
    val redCount: Int,
    val yellowCount: Int,
    val greenCount: Int,
    val greenPlusCount: Int,
    val contributors: List<EamContributor>
)

data class DashboardState(
    val categories: List<CategorySummary> = emptyList(),
    val totalEams: Int = 0,
    val lastUpdateMillis: Long? = null
) {
    val isEmpty: Boolean get() = totalEams == 0
}
