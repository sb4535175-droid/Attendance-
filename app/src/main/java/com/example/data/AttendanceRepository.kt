package com.example.data

import android.content.Context
import com.example.R
import com.example.model.AttendanceStatus
import com.example.model.DayOfWeekKey
import com.example.model.DefaultRosterData
import com.example.model.StudentAttendance
import com.example.model.StudentImportRow
import com.google.firebase.Firebase
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.auth.auth
import com.google.firebase.firestore.DocumentSnapshot
import com.google.firebase.firestore.FieldValue
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.FirebaseFirestoreException
import com.google.firebase.firestore.Query
import com.google.firebase.firestore.snapshots
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.emitAll
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.tasks.await
import java.util.UUID

class AttendanceRepository(
    private val db: FirebaseFirestore,
    private val auth: FirebaseAuth = Firebase.auth
) {
    constructor(context: Context) : this(
        FirebaseFirestore.getInstance(
            context.applicationContext.getString(R.string.firestore_database_id)
        )
    )

    private fun requireUserId(): String {
        return auth.currentUser?.uid
            ?: throw IllegalStateException("User must be signed in with Google before accessing Firestore.")
    }

    private fun studentsCollection(userId: String) =
        db.collection("users").document(userId).collection("students")

    fun observeStudents(userId: String): Flow<List<StudentAttendance>> = flow {
        val uid = requireUserId()
        check(uid == userId) { "Signed-in user changed; refusing cross-user read." }
        val path = "users/$uid/students"
        emitAll(
            studentsCollection(uid)
                .orderBy("slNo", Query.Direction.ASCENDING)
                .snapshots()
                .map { snapshot ->
                    snapshot.toObjects(
                        StudentAttendance::class.java,
                        DocumentSnapshot.ServerTimestampBehavior.ESTIMATE
                    )
                }
                .catch { error ->
                    val firestoreError = generateSequence(error) { it.cause }
                        .filterIsInstance<FirebaseFirestoreException>()
                        .firstOrNull()
                    if (firestoreError == null && error is CancellationException) throw error
                    val exceptionToLog = firestoreError ?: (error as? Exception)
                    if (exceptionToLog != null && auth.currentUser?.uid == uid) {
                        handleFirestoreError(exceptionToLog, OperationType.LIST, path)
                    }
                    throw error
                }
        )
    }

    suspend fun seedDefaultRosterIfEmpty(userId: String): Result<Boolean> {
        val path = "users/$userId/students"
        return try {
            val uid = requireUserId()
            check(uid == userId) { "Signed-in user mismatch." }
            val existing = studentsCollection(uid).limit(1).get().await()
            if (!existing.isEmpty) {
                return Result.success(false)
            }
            writeImportRowsInBatches(uid, DefaultRosterData.DEFAULT_STUDENTS)
            Result.success(true)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, path)
            Result.failure(e)
        }
    }

    suspend fun toggleStudentStatus(
        userId: String,
        studentId: String,
        day: DayOfWeekKey,
        newStatus: AttendanceStatus
    ): Result<Unit> {
        val docPath = "users/$userId/students/$studentId"
        return try {
            val uid = requireUserId()
            check(uid == userId) { "Signed-in user changed; refusing cross-user write." }
            require(studentId.isNotBlank()) { "Student document ID must not be blank." }
            studentsCollection(uid).document(studentId).update(
                mapOf(
                    day.fieldName to newStatus.code,
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            ).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, docPath)
            Result.failure(e)
        }
    }

    suspend fun markStudentsBatch(
        userId: String,
        studentIds: List<String>,
        day: DayOfWeekKey,
        status: AttendanceStatus
    ): Result<Unit> {
        val path = "users/$userId/students"
        return try {
            val uid = requireUserId()
            check(uid == userId) { "Signed-in user changed; refusing cross-user write." }
            val validIds = studentIds.filter { it.isNotBlank() }
            if (validIds.isEmpty()) return Result.success(Unit)

            validIds.chunked(BATCH_CHUNK_SIZE).forEach { chunk ->
                val batch = db.batch()
                chunk.forEach { docId ->
                    val ref = studentsCollection(uid).document(docId)
                    batch.update(
                        ref,
                        mapOf(
                            day.fieldName to status.code,
                            "updatedAt" to FieldValue.serverTimestamp()
                        )
                    )
                }
                batch.commit().await()
            }
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, path)
            Result.failure(e)
        }
    }

    suspend fun addStudent(
        userId: String,
        slNo: Long,
        regNo: String,
        name: String,
        className: String
    ): Result<Unit> {
        val path = "users/$userId/students"
        return try {
            val uid = requireUserId()
            check(uid == userId) { "Signed-in user changed; refusing cross-user write." }

            val cleanReg = regNo.trim()
            val cleanName = name.trim()
            val cleanClass = className.trim()

            require(slNo in 1L..100000L) { "Serial number must be between 1 and 100000." }
            require(cleanReg.length in 1..50) { "Registration No must be 1 to 50 characters." }
            require(cleanName.length in 1..100) { "Student name must be 1 to 100 characters." }
            require(cleanClass.length in 1..80) { "Class name must be 1 to 80 characters." }

            val docId = "stu_${slNo}_${UUID.randomUUID().toString().replace("-", "").take(8)}"
            val payload = buildCreatePayload(
                uid = uid,
                row = StudentImportRow(
                    slNo = slNo,
                    regNo = cleanReg,
                    name = cleanName,
                    className = cleanClass
                )
            )
            studentsCollection(uid).document(docId).set(payload).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, path)
            Result.failure(e)
        }
    }

    suspend fun deleteStudent(userId: String, studentId: String): Result<Unit> {
        val docPath = "users/$userId/students/$studentId"
        return try {
            val uid = requireUserId()
            check(uid == userId) { "Signed-in user changed; refusing cross-user delete." }
            require(studentId.isNotBlank()) { "Student ID must not be blank." }
            studentsCollection(uid).document(studentId).delete().await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.DELETE, docPath)
            Result.failure(e)
        }
    }

    suspend fun replaceRosterFromImport(
        userId: String,
        rows: List<StudentImportRow>
    ): Result<Int> {
        val path = "users/$userId/students"
        return try {
            val uid = requireUserId()
            check(uid == userId) { "Signed-in user changed; refusing cross-user write." }
            require(rows.isNotEmpty()) { "No valid student rows found to import." }

            rows.forEach { row ->
                require(row.slNo in 1L..100000L) { "Invalid serial number ${row.slNo}." }
                require(row.regNo.trim().length in 1..50) { "Invalid registration number for ${row.name}." }
                require(row.name.trim().length in 1..100) { "Invalid name for Sl No ${row.slNo}." }
                require(row.className.trim().length in 1..80) { "Invalid class for ${row.name}." }
            }

            val existingDocs = studentsCollection(uid).get().await().documents
            existingDocs.chunked(BATCH_CHUNK_SIZE).forEach { chunk ->
                val batch = db.batch()
                chunk.forEach { doc -> batch.delete(doc.reference) }
                batch.commit().await()
            }

            writeImportRowsInBatches(uid, rows)
            Result.success(rows.size)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.WRITE, path)
            Result.failure(e)
        }
    }

    suspend fun restoreDefaultRoster(userId: String): Result<Int> {
        return replaceRosterFromImport(userId, DefaultRosterData.DEFAULT_STUDENTS)
    }

    private suspend fun writeImportRowsInBatches(uid: String, rows: List<StudentImportRow>) {
        rows.chunked(BATCH_CHUNK_SIZE).forEachIndexed { batchIdx, chunk ->
            val batch = db.batch()
            chunk.forEachIndexed { itemIdx, row ->
                val globalIndex = batchIdx * BATCH_CHUNK_SIZE + itemIdx
                val docId = "stu_${row.slNo}_$globalIndex"
                val ref = studentsCollection(uid).document(docId)
                batch.set(ref, buildCreatePayload(uid, row))
            }
            batch.commit().await()
        }
    }

    private fun buildCreatePayload(uid: String, row: StudentImportRow): Map<String, Any> {
        return mapOf(
            "userId" to uid,
            "slNo" to row.slNo,
            "regNo" to row.regNo.trim(),
            "name" to row.name.trim(),
            "className" to row.className.trim(),
            "sunday" to AttendanceStatus.fromCode(row.sunday).code,
            "monday" to AttendanceStatus.fromCode(row.monday).code,
            "tuesday" to AttendanceStatus.fromCode(row.tuesday).code,
            "wednesday" to AttendanceStatus.fromCode(row.wednesday).code,
            "thursday" to AttendanceStatus.fromCode(row.thursday).code,
            "friday" to AttendanceStatus.fromCode(row.friday).code,
            "saturday" to AttendanceStatus.fromCode(row.saturday).code,
            "createdAt" to FieldValue.serverTimestamp(),
            "updatedAt" to FieldValue.serverTimestamp()
        )
    }

    private companion object {
        const val BATCH_CHUNK_SIZE = 400
    }
}
