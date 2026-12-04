package com.example.chwtracker.domain

import org.junit.Assert.assertEquals
import org.junit.Assert.assertThrows
import org.junit.Test

class ServiceEquipmentRulesTest {
    @Test
    fun trimsDisplayNameAndNormalizesCaseUsingRootLocale() {
        val result = ServiceEquipmentRules.normalizeName("  AHU-Podium01-Part04  ")
        assertEquals("AHU-Podium01-Part04", result.displayName)
        assertEquals("ahu-podium01-part04", result.normalizedName)
    }

    @Test
    fun acceptsDistinctiveNonNumericEquipmentIdentifiers() {
        val result = ServiceEquipmentRules.normalizeName("FreshAir-Service-Part07")
        assertEquals("freshair-service-part07", result.normalizedName)
    }

    @Test
    fun rejectsBlankEquipmentIdentifier() {
        assertThrows(IllegalArgumentException::class.java) {
            ServiceEquipmentRules.normalizeName("   ")
        }
    }

    @Test
    fun rejectsOverlongEquipmentIdentifier() {
        assertThrows(IllegalArgumentException::class.java) {
            ServiceEquipmentRules.normalizeName("A".repeat(121))
        }
    }

    @Test
    fun rejectsControlCharacters() {
        assertThrows(IllegalArgumentException::class.java) {
            ServiceEquipmentRules.normalizeName("AHU\nPart04")
        }
    }
}
