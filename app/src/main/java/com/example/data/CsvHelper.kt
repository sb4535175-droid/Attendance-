package com.example.data

import com.example.model.AttendanceStatus
import com.example.model.DayOfWeekKey
import com.example.model.StudentAttendance
import com.example.model.StudentImportRow

object CsvHelper {

    fun exportToCsv(students: List<StudentAttendance>): String {
        val sb = StringBuilder()
        val headers = listOf(
            "Sl No",
            "Registration No",
            "Student Name",
            "Class",
            "Sunday",
            "Monday",
            "Tuesday",
            "Wednesday",
            "Thursday",
            "Friday",
            "Saturday",
            "Present",
            "Absent"
        )
        sb.append(headers.joinToString(",")).append("\n")

        students.sortedBy { it.slNo }.forEach { s ->
            val row = listOf(
                s.slNo.toString(),
                escapeCsv(s.regNo),
                escapeCsv(s.name),
                escapeCsv(s.className),
                s.statusFor(DayOfWeekKey.SUNDAY).code,
                s.statusFor(DayOfWeekKey.MONDAY).code,
                s.statusFor(DayOfWeekKey.TUESDAY).code,
                s.statusFor(DayOfWeekKey.WEDNESDAY).code,
                s.statusFor(DayOfWeekKey.THURSDAY).code,
                s.statusFor(DayOfWeekKey.FRIDAY).code,
                s.statusFor(DayOfWeekKey.SATURDAY).code,
                s.presentCount().toString(),
                s.absentCount().toString()
            )
            sb.append(row.joinToString(",")).append("\n")
        }
        return sb.toString()
    }

    fun parseCsv(csvContent: String): List<StudentImportRow> {
        val lines = csvContent
            .replace("\uFEFF", "")
            .split(Regex("\\r?\\n"))
            .filter { it.isNotBlank() }

        if (lines.size <= 1) return emptyList()

        val parsed = mutableListOf<StudentImportRow>()
        for (i in 1 until lines.size) {
            val cols = parseCsvLine(lines[i])
            if (cols.size < 3) continue
            val sl = cols.getOrNull(0)?.trim()?.toLongOrNull() ?: continue
            if (sl < 1L || sl > 100000L) continue
            val regNo = cols.getOrNull(1)?.trim()?.take(50).orEmpty()
            val name = cols.getOrNull(2)?.trim()?.take(100).orEmpty()
            if (regNo.isBlank() || name.isBlank()) continue
            val className = cols.getOrNull(3)?.trim()?.take(80).orEmpty().ifBlank { "Unassigned" }

            parsed.add(
                StudentImportRow(
                    slNo = sl,
                    regNo = regNo,
                    name = name,
                    className = className,
                    sunday = AttendanceStatus.fromCode(cols.getOrNull(4)).code,
                    monday = AttendanceStatus.fromCode(cols.getOrNull(5)).code,
                    tuesday = AttendanceStatus.fromCode(cols.getOrNull(6)).code,
                    wednesday = AttendanceStatus.fromCode(cols.getOrNull(7)).code,
                    thursday = AttendanceStatus.fromCode(cols.getOrNull(8)).code,
                    friday = AttendanceStatus.fromCode(cols.getOrNull(9)).code,
                    saturday = AttendanceStatus.fromCode(cols.getOrNull(10)).code
                )
            )
        }
        return parsed
    }

    private fun escapeCsv(value: String): String {
        val needsQuotes = value.contains(',') || value.contains('"') || value.contains('\n')
        return if (needsQuotes) {
            "\"${value.replace("\"", "\"\"")}\""
        } else {
            value
        }
    }

    private fun parseCsvLine(line: String): List<String> {
        val result = mutableListOf<String>()
        val current = StringBuilder()
        var inQuotes = false
        var i = 0
        while (i < line.length) {
            val ch = line[i]
            when {
                ch == '"' -> {
                    if (inQuotes && i + 1 < line.length && line[i + 1] == '"') {
                        current.append('"')
                        i++
                    } else {
                        inQuotes = !inQuotes
                    }
                }
                ch == ',' && !inQuotes -> {
                    result.add(current.toString().trim())
                    current.setLength(0)
                }
                else -> current.append(ch)
            }
            i++
        }
        result.add(current.toString().trim())
        return result
    }
}
