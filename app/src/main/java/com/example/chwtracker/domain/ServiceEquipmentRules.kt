package com.example.chwtracker.domain

import java.util.Locale

data class NormalizedEquipmentName(
    val displayName: String,
    val normalizedName: String
)

object ServiceEquipmentRules {
    fun normalizeName(input: String): NormalizedEquipmentName {
        val display = input.trim()
        require(display.isNotEmpty()) { "Equipment name cannot be blank" }
        require(display.length <= 120) { "Equipment name cannot exceed 120 characters" }
        require(display.none { it.isISOControl() }) { "Equipment name contains unsupported control characters" }
        return NormalizedEquipmentName(
            displayName = display,
            normalizedName = display.lowercase(Locale.ROOT)
        )
    }
}
