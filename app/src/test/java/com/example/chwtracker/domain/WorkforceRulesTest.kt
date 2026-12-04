package com.example.chwtracker.domain

import org.junit.Assert.assertEquals
import org.junit.Assert.assertThrows
import org.junit.Test

class WorkforceRulesTest {
    @Test
    fun workerCodeIsTrimmedAndCaseNormalized() {
        assertEquals("CHW-007", WorkforceRules.normalizeWorkerCode("  chw-007 "))
    }

    @Test
    fun workerCodeRejectsUnsupportedCharacters() {
        assertThrows(IllegalArgumentException::class.java) {
            WorkforceRules.normalizeWorkerCode("CHW 007")
        }
    }

    @Test
    fun workerNameCollapsesWhitespace() {
        assertEquals("Ahmed Ali", WorkforceRules.validateWorkerName("  Ahmed   Ali  "))
    }

    @Test
    fun blankTeamNameIsRejected() {
        assertThrows(IllegalArgumentException::class.java) {
            WorkforceRules.validateTeamName("  ")
        }
    }

    @Test
    fun attendanceDateMustBeRealIsoDate() {
        WorkforceRules.validateAttendanceDate("2026-12-04")
        assertThrows(IllegalArgumentException::class.java) {
            WorkforceRules.validateAttendanceDate("2026-02-30")
        }
    }

    @Test
    fun groupCannotContainDuplicateWorker() {
        assertThrows(IllegalArgumentException::class.java) {
            WorkforceRules.requireGroupMembersNotEmpty(listOf(1L, 1L))
        }
    }

    @Test
    fun temporaryGroupMustHaveAtLeastOneWorker() {
        assertThrows(IllegalArgumentException::class.java) {
            WorkforceRules.requireGroupMembersNotEmpty(emptyList())
        }
    }
}
