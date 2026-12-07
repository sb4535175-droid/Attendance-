package com.example.ui

import android.util.Log
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.data.AttendanceRepository
import com.example.data.CsvHelper
import com.example.model.AttendanceStatus
import com.example.model.DayOfWeekKey
import com.example.model.DefaultRosterData
import com.example.model.StudentAttendance
import com.google.firebase.firestore.FirebaseFirestoreException
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asSharedFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

sealed interface UiState<out T> {
    data object Loading : UiState<Nothing>
    data class Success<T>(val data: T) : UiState<T>
    data class Error(val message: String) : UiState<Nothing>
}

class AttendanceViewModel(
    private val repository: AttendanceRepository,
    private val currentUserId: String
) : ViewModel() {

    val studentsState: StateFlow<UiState<List<StudentAttendance>>> =
        repository.observeStudents(currentUserId)
            .map<List<StudentAttendance>, UiState<List<StudentAttendance>>> { UiState.Success(it) }
            .catch { error ->
                val firestoreError = generateSequence(error) { it.cause }
                    .filterIsInstance<FirebaseFirestoreException>()
                    .firstOrNull()
                if (firestoreError == null && error is CancellationException) throw error
                val rootError = firestoreError ?: error
                Log.w(TAG, "Error observing students", rootError)
                emit(UiState.Error(rootError.message ?: "Failed to load student register."))
            }
            .stateIn(
                scope = viewModelScope,
                started = SharingStarted.WhileSubscribed(STOP_TIMEOUT_MILLIS),
                initialValue = UiState.Loading
            )

    private val _selectedDay = MutableStateFlow(DayOfWeekKey.today())
    val selectedDay: StateFlow<DayOfWeekKey> = _selectedDay.asStateFlow()

    private val _selectedClass = MutableStateFlow(DefaultRosterData.ALL_CLASSES)
    val selectedClass: StateFlow<String> = _selectedClass.asStateFlow()

    private val _searchQuery = MutableStateFlow("")
    val searchQuery: StateFlow<String> = _searchQuery.asStateFlow()

    private val _isBusy = MutableStateFlow(false)
    val isBusy: StateFlow<Boolean> = _isBusy.asStateFlow()

    private val _messages = MutableSharedFlow<String>(extraBufferCapacity = 4)
    val messages: SharedFlow<String> = _messages.asSharedFlow()

    init {
        viewModelScope.launch {
            repository.seedDefaultRosterIfEmpty(currentUserId)
        }
    }

    fun selectDay(day: DayOfWeekKey) {
        _selectedDay.value = day
    }

    fun selectClass(className: String) {
        _selectedClass.value = className
    }

    fun updateSearchQuery(query: String) {
        _searchQuery.value = query
    }

    fun toggleStudentStatus(student: StudentAttendance, tappedStatus: AttendanceStatus) {
        val day = _selectedDay.value
        val currentStatus = student.statusFor(day)
        val nextStatus = if (currentStatus == tappedStatus) {
            AttendanceStatus.UNMARKED
        } else {
            tappedStatus
        }

        viewModelScope.launch {
            val result = repository.toggleStudentStatus(
                userId = currentUserId,
                studentId = student.id,
                day = day,
                newStatus = nextStatus
            )
            result.onFailure { err ->
                _messages.tryEmit(err.localizedMessage ?: "Failed to update attendance.")
            }
        }
    }

    fun markFiltered(filtered: List<StudentAttendance>, status: AttendanceStatus) {
        if (filtered.isEmpty()) return
        val day = _selectedDay.value
        viewModelScope.launch {
            _isBusy.value = true
            val result = repository.markStudentsBatch(
                userId = currentUserId,
                studentIds = filtered.map { it.id },
                day = day,
                status = status
            )
            _isBusy.value = false
            result.onSuccess {
                val label = if (status == AttendanceStatus.PRESENT) "Present" else "Absent"
                _messages.tryEmit("Marked ${filtered.size} students as $label for ${day.label}.")
            }.onFailure { err ->
                _messages.tryEmit(err.localizedMessage ?: "Bulk update failed.")
            }
        }
    }

    fun addStudent(slNoText: String, regNo: String, name: String, className: String) {
        val slNo = slNoText.trim().toLongOrNull()
        if (slNo == null || slNo !in 1L..100000L) {
            _messages.tryEmit("Enter a valid serial number (1–100000).")
            return
        }
        if (regNo.isBlank() || name.isBlank() || className.isBlank()) {
            _messages.tryEmit("Registration No, Student Name, and Class are required.")
            return
        }

        viewModelScope.launch {
            _isBusy.value = true
            val result = repository.addStudent(
                userId = currentUserId,
                slNo = slNo,
                regNo = regNo,
                name = name,
                className = className
            )
            _isBusy.value = false
            result.onSuccess {
                _messages.tryEmit("Added $name to $className.")
            }.onFailure { err ->
                _messages.tryEmit(err.localizedMessage ?: "Failed to add student.")
            }
        }
    }

    fun deleteStudent(student: StudentAttendance) {
        viewModelScope.launch {
            val result = repository.deleteStudent(currentUserId, student.id)
            result.onSuccess {
                _messages.tryEmit("Removed ${student.name}.")
            }.onFailure { err ->
                _messages.tryEmit(err.localizedMessage ?: "Failed to remove student.")
            }
        }
    }

    fun importCsvContent(csvContent: String) {
        val rows = CsvHelper.parseCsv(csvContent)
        if (rows.isEmpty()) {
            _messages.tryEmit("No valid student rows found. Check CSV columns (Sl No, Registration No, Student Name, Class, Sunday..Saturday).")
            return
        }

        viewModelScope.launch {
            _isBusy.value = true
            val result = repository.replaceRosterFromImport(currentUserId, rows)
            _isBusy.value = false
            result.onSuccess { count ->
                _selectedClass.value = DefaultRosterData.ALL_CLASSES
                _messages.tryEmit("Imported $count students successfully.")
            }.onFailure { err ->
                _messages.tryEmit(err.localizedMessage ?: "CSV import failed.")
            }
        }
    }

    fun restoreDefaultRoster() {
        viewModelScope.launch {
            _isBusy.value = true
            val result = repository.restoreDefaultRoster(currentUserId)
            _isBusy.value = false
            result.onSuccess { count ->
                _selectedClass.value = DefaultRosterData.ALL_CLASSES
                _messages.tryEmit("Restored $count default roster records.")
            }.onFailure { err ->
                _messages.tryEmit(err.localizedMessage ?: "Failed to restore default roster.")
            }
        }
    }

    fun buildCsvExport(students: List<StudentAttendance>): String {
        return CsvHelper.exportToCsv(students)
    }

    fun emitMessage(message: String) {
        _messages.tryEmit(message)
    }

    private companion object {
        const val TAG = "AttendanceVM"
        const val STOP_TIMEOUT_MILLIS = 5000L
    }
}
