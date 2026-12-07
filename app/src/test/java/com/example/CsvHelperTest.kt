package com.example

import com.example.data.CsvHelper
import com.example.model.StudentAttendance
import org.junit.Assert.assertEquals
import org.junit.Test

class CsvHelperTest {

    @Test
    fun `export and reimport preserves student attendance fields`() {
        val sample = listOf(
            StudentAttendance(
                id = "stu_1",
                userId = "u1",
                slNo = 1L,
                regNo = "MKU/26/648",
                name = "SK MASUD",
                className = "Class I (Nazira 1 A)",
                sunday = "A",
                monday = "P",
                tuesday = "P"
            ),
            StudentAttendance(
                id = "stu_2",
                userId = "u1",
                slNo = 2L,
                regNo = "MKU/26/649",
                name = "ARIYANA, MONDOL",
                className = "Class I (Nazira 1 A)",
                sunday = "P",
                monday = "P"
            )
        )

        val csv = CsvHelper.exportToCsv(sample)
        val parsed = CsvHelper.parseCsv(csv)

        assertEquals(2, parsed.size)
        assertEquals(1L, parsed[0].slNo)
        assertEquals("MKU/26/648", parsed[0].regNo)
        assertEquals("SK MASUD", parsed[0].name)
        assertEquals("A", parsed[0].sunday)
        assertEquals("P", parsed[0].monday)
        assertEquals("P", parsed[0].tuesday)

        assertEquals(2L, parsed[1].slNo)
        assertEquals("ARIYANA, MONDOL", parsed[1].name)
        assertEquals("P", parsed[1].sunday)
    }
}
