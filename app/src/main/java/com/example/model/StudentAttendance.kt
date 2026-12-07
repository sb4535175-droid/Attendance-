package com.example.model

import androidx.annotation.Keep
import com.google.firebase.Timestamp
import com.google.firebase.firestore.DocumentId
import com.google.firebase.firestore.IgnoreExtraProperties
import com.google.firebase.firestore.ServerTimestamp
import java.util.Calendar

enum class DayOfWeekKey(
    val label: String,
    val shortLabel: String,
    val fieldName: String
) {
    SUNDAY("Sunday", "Sun", "sunday"),
    MONDAY("Monday", "Mon", "monday"),
    TUESDAY("Tuesday", "Tue", "tuesday"),
    WEDNESDAY("Wednesday", "Wed", "wednesday"),
    THURSDAY("Thursday", "Thu", "thursday"),
    FRIDAY("Friday", "Fri", "friday"),
    SATURDAY("Saturday", "Sat", "saturday");

    companion object {
        fun today(): DayOfWeekKey {
            return when (Calendar.getInstance().get(Calendar.DAY_OF_WEEK)) {
                Calendar.SUNDAY -> SUNDAY
                Calendar.MONDAY -> MONDAY
                Calendar.TUESDAY -> TUESDAY
                Calendar.WEDNESDAY -> WEDNESDAY
                Calendar.THURSDAY -> THURSDAY
                Calendar.FRIDAY -> FRIDAY
                Calendar.SATURDAY -> SATURDAY
                else -> MONDAY
            }
        }
    }
}

enum class AttendanceStatus(val code: String) {
    UNMARKED(""),
    PRESENT("P"),
    ABSENT("A");

    companion object {
        fun fromCode(raw: String?): AttendanceStatus {
            val normalized = raw?.trim()?.uppercase() ?: ""
            return entries.firstOrNull { it.code == normalized } ?: UNMARKED
        }
    }
}

@Keep
@IgnoreExtraProperties
data class StudentAttendance(
    @DocumentId val id: String = "",
    val userId: String = "",
    val slNo: Long = 0L,
    val regNo: String = "",
    val name: String = "",
    val className: String = "",
    val sunday: String = "",
    val monday: String = "",
    val tuesday: String = "",
    val wednesday: String = "",
    val thursday: String = "",
    val friday: String = "",
    val saturday: String = "",
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
) {
    fun statusFor(day: DayOfWeekKey): AttendanceStatus {
        val raw = when (day) {
            DayOfWeekKey.SUNDAY -> sunday
            DayOfWeekKey.MONDAY -> monday
            DayOfWeekKey.TUESDAY -> tuesday
            DayOfWeekKey.WEDNESDAY -> wednesday
            DayOfWeekKey.THURSDAY -> thursday
            DayOfWeekKey.FRIDAY -> friday
            DayOfWeekKey.SATURDAY -> saturday
        }
        return AttendanceStatus.fromCode(raw)
    }

    fun presentCount(): Int = DayOfWeekKey.entries.count { statusFor(it) == AttendanceStatus.PRESENT }

    fun absentCount(): Int = DayOfWeekKey.entries.count { statusFor(it) == AttendanceStatus.ABSENT }

    fun markedCount(): Int = DayOfWeekKey.entries.count { statusFor(it) != AttendanceStatus.UNMARKED }
}

data class StudentImportRow(
    val slNo: Long,
    val regNo: String,
    val name: String,
    val className: String,
    val sunday: String = "",
    val monday: String = "",
    val tuesday: String = "",
    val wednesday: String = "",
    val thursday: String = "",
    val friday: String = "",
    val saturday: String = ""
)
