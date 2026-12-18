package com.example.fluxio

import org.junit.Assert.assertEquals
import org.junit.Assert.assertThrows
import org.junit.Test

class LabFileTest {
    @Test fun automaticBoundsAndRounding() {
        assertEquals(5 * LAB_MIB, labPartBytes(1, null))
        assertEquals(25 * LAB_MIB + 1, labPartBytes(100 * LAB_MIB + 1, null))
        assertEquals(32 * LAB_MIB, labPartBytes(5120 * LAB_MIB, null))
        assertEquals(LAB_MIB, labPartBytes(5120 * LAB_MIB, 1))
    }

    @Test fun rejectInvalidPlan() {
        for (size in listOf(-1L, 0L, 5120 * LAB_MIB + 1))
            assertThrows(IllegalArgumentException::class.java) { labPartBytes(size, null) }
        assertThrows(IllegalArgumentException::class.java) { labPartBytes(1, 0) }
    }
}
