package com.carlog.garage.data.remote

import android.content.Context
import com.carlog.garage.domain.model.ExpenseEntry
import com.carlog.garage.domain.model.FuelEntry
import com.carlog.garage.domain.model.MaintenanceSchedule
import com.carlog.garage.domain.model.VehicleProfile
import com.example.R
import com.google.firebase.Firebase
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.auth.auth
import com.google.firebase.firestore.DocumentReference
import com.google.firebase.firestore.DocumentSnapshot
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.FirebaseFirestoreException
import com.google.firebase.firestore.snapshots
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.emitAll
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.tasks.await

data class CloudSnapshotBundle(
    val fuelLogs: List<FuelEntry>,
    val expenses: List<ExpenseEntry>,
    val maintenance: List<MaintenanceSchedule>,
    val profile: VehicleProfile?
)

class CloudSyncDataSource(
    private val db: FirebaseFirestore,
    private val auth: FirebaseAuth = Firebase.auth
) {
    constructor(context: Context) : this(
        db = FirebaseFirestore.getInstance(
            context.applicationContext.getString(R.string.firestore_database_id)
        )
    )

    private fun requireUserId(): String {
        return auth.currentUser?.uid?.takeIf { it.isNotBlank() }
            ?: throw IllegalStateException("Google Sign-In is required before accessing cloud sync.")
    }

    private fun fuelCollection(uid: String) =
        db.collection("users").document(uid).collection("fuelLogs")

    private fun expenseCollection(uid: String) =
        db.collection("users").document(uid).collection("expenses")

    private fun maintenanceCollection(uid: String) =
        db.collection("users").document(uid).collection("maintenance")

    private fun preferencesDoc(uid: String) =
        db.collection("users").document(uid).collection("preferences").document("vehicle")

    suspend fun fetchAllCloudData(localNotificationsEnabled: Boolean): Result<CloudSnapshotBundle> {
        var currentPath = "users"
        return try {
            val uid = requireUserId()

            currentPath = "users/$uid/fuelLogs"
            val fuelSnapshot = fuelCollection(uid).get().await()
            val fuelLogs = fuelSnapshot.toObjects(
                FuelLogRemoteDoc::class.java,
                DocumentSnapshot.ServerTimestampBehavior.ESTIMATE
            ).map { it.toDomain() }

            currentPath = "users/$uid/expenses"
            val expenseSnapshot = expenseCollection(uid).get().await()
            val expenses = expenseSnapshot.toObjects(
                ExpenseRemoteDoc::class.java,
                DocumentSnapshot.ServerTimestampBehavior.ESTIMATE
            ).map { it.toDomain() }

            currentPath = "users/$uid/maintenance"
            val maintSnapshot = maintenanceCollection(uid).get().await()
            val maintenance = maintSnapshot.toObjects(
                MaintenanceRemoteDoc::class.java,
                DocumentSnapshot.ServerTimestampBehavior.ESTIMATE
            ).map { it.toDomain() }

            currentPath = "users/$uid/preferences/vehicle"
            val prefSnapshot = preferencesDoc(uid).get().await()
            val profile = if (prefSnapshot.exists()) {
                prefSnapshot.toObject(
                    VehiclePreferencesRemoteDoc::class.java,
                    DocumentSnapshot.ServerTimestampBehavior.ESTIMATE
                )?.toDomain(localNotificationsEnabled)
            } else {
                null
            }

            Result.success(
                CloudSnapshotBundle(
                    fuelLogs = fuelLogs,
                    expenses = expenses,
                    maintenance = maintenance,
                    profile = profile
                )
            )
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.LIST, currentPath)
            Result.failure(e)
        }
    }

    fun observeFuelLogs(uid: String): Flow<List<FuelEntry>> = flow {
        val signedInUid = requireUserId()
        check(signedInUid == uid) { "Signed-in account changed." }
        val path = "users/$uid/fuelLogs"
        emitAll(
            fuelCollection(uid)
                .snapshots()
                .map { snapshot ->
                    snapshot.toObjects(
                        FuelLogRemoteDoc::class.java,
                        DocumentSnapshot.ServerTimestampBehavior.ESTIMATE
                    ).map { it.toDomain() }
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

    fun observeExpenses(uid: String): Flow<List<ExpenseEntry>> = flow {
        val signedInUid = requireUserId()
        check(signedInUid == uid) { "Signed-in account changed." }
        val path = "users/$uid/expenses"
        emitAll(
            expenseCollection(uid)
                .snapshots()
                .map { snapshot ->
                    snapshot.toObjects(
                        ExpenseRemoteDoc::class.java,
                        DocumentSnapshot.ServerTimestampBehavior.ESTIMATE
                    ).map { it.toDomain() }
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

    fun observeMaintenance(uid: String): Flow<List<MaintenanceSchedule>> = flow {
        val signedInUid = requireUserId()
        check(signedInUid == uid) { "Signed-in account changed." }
        val path = "users/$uid/maintenance"
        emitAll(
            maintenanceCollection(uid)
                .snapshots()
                .map { snapshot ->
                    snapshot.toObjects(
                        MaintenanceRemoteDoc::class.java,
                        DocumentSnapshot.ServerTimestampBehavior.ESTIMATE
                    ).map { it.toDomain() }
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

    suspend fun upsertFuelLog(entry: FuelEntry): Result<Unit> {
        var path = "users/unauthenticated/fuelLogs/${entry.recordKey}"
        return try {
            val uid = requireUserId()
            val ref = fuelCollection(uid).document(sanitizeDocumentId(entry.recordKey))
            path = ref.path
            upsertSingleDocument(
                ref = ref,
                createMap = FuelLogRemoteDoc.toCreateMap(entry),
                updateMap = FuelLogRemoteDoc.toUpdateMap(entry)
            )
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.WRITE, path)
            Result.failure(e)
        }
    }

    suspend fun deleteFuelLog(recordKey: String): Result<Unit> {
        var path = "users/unauthenticated/fuelLogs/$recordKey"
        return try {
            val uid = requireUserId()
            val ref = fuelCollection(uid).document(sanitizeDocumentId(recordKey))
            path = ref.path
            ref.delete().await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.DELETE, path)
            Result.failure(e)
        }
    }

    suspend fun upsertExpense(entry: ExpenseEntry): Result<Unit> {
        var path = "users/unauthenticated/expenses/${entry.recordKey}"
        return try {
            val uid = requireUserId()
            val ref = expenseCollection(uid).document(sanitizeDocumentId(entry.recordKey))
            path = ref.path
            upsertSingleDocument(
                ref = ref,
                createMap = ExpenseRemoteDoc.toCreateMap(entry),
                updateMap = ExpenseRemoteDoc.toUpdateMap(entry)
            )
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.WRITE, path)
            Result.failure(e)
        }
    }

    suspend fun deleteExpense(recordKey: String): Result<Unit> {
        var path = "users/unauthenticated/expenses/$recordKey"
        return try {
            val uid = requireUserId()
            val ref = expenseCollection(uid).document(sanitizeDocumentId(recordKey))
            path = ref.path
            ref.delete().await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.DELETE, path)
            Result.failure(e)
        }
    }

    suspend fun upsertMaintenance(schedule: MaintenanceSchedule): Result<Unit> {
        var path = "users/unauthenticated/maintenance/${schedule.recordKey}"
        return try {
            val uid = requireUserId()
            val ref = maintenanceCollection(uid).document(sanitizeDocumentId(schedule.recordKey))
            path = ref.path
            upsertSingleDocument(
                ref = ref,
                createMap = MaintenanceRemoteDoc.toCreateMap(schedule),
                updateMap = MaintenanceRemoteDoc.toUpdateMap(schedule)
            )
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.WRITE, path)
            Result.failure(e)
        }
    }

    suspend fun deleteMaintenance(recordKey: String): Result<Unit> {
        var path = "users/unauthenticated/maintenance/$recordKey"
        return try {
            val uid = requireUserId()
            val ref = maintenanceCollection(uid).document(sanitizeDocumentId(recordKey))
            path = ref.path
            ref.delete().await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.DELETE, path)
            Result.failure(e)
        }
    }

    suspend fun upsertVehiclePreferences(profile: VehicleProfile): Result<Unit> {
        var path = "users/unauthenticated/preferences/vehicle"
        return try {
            val uid = requireUserId()
            val ref = preferencesDoc(uid)
            path = ref.path
            upsertSingleDocument(
                ref = ref,
                createMap = VehiclePreferencesRemoteDoc.toCreateMap(profile),
                updateMap = VehiclePreferencesRemoteDoc.toUpdateMap(profile)
            )
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.WRITE, path)
            Result.failure(e)
        }
    }

    /**
     * Pushes a complete bundle of records to Firestore, optionally deleting remote documents
     * that are not in the pushed dataset (used for Replace sync or Replace JSON import).
     */
    suspend fun pushBundle(
        fuelLogs: List<FuelEntry>,
        expenses: List<ExpenseEntry>,
        maintenance: List<MaintenanceSchedule>,
        profile: VehicleProfile,
        deleteMissingRemote: Boolean
    ): Result<Unit> {
        var path = "users/batch"
        return try {
            val uid = requireUserId()
            path = "users/$uid"

            val existingFuelIds = fuelCollection(uid).get().await().documents.map { it.id }.toSet()
            val existingExpIds = expenseCollection(uid).get().await().documents.map { it.id }.toSet()
            val existingMaintIds = maintenanceCollection(uid).get().await().documents.map { it.id }.toSet()
            val prefExists = preferencesDoc(uid).get().await().exists()

            val operations = mutableListOf<(com.google.firebase.firestore.WriteBatch) -> Unit>()

            val incomingFuelIds = mutableSetOf<String>()
            fuelLogs.forEach { entry ->
                val docId = sanitizeDocumentId(entry.recordKey)
                incomingFuelIds.add(docId)
                val ref = fuelCollection(uid).document(docId)
                if (docId in existingFuelIds) {
                    operations.add { batch -> batch.update(ref, FuelLogRemoteDoc.toUpdateMap(entry)) }
                } else {
                    operations.add { batch -> batch.set(ref, FuelLogRemoteDoc.toCreateMap(entry)) }
                }
            }
            if (deleteMissingRemote) {
                (existingFuelIds - incomingFuelIds).forEach { staleId ->
                    val ref = fuelCollection(uid).document(staleId)
                    operations.add { batch -> batch.delete(ref) }
                }
            }

            val incomingExpIds = mutableSetOf<String>()
            expenses.forEach { entry ->
                val docId = sanitizeDocumentId(entry.recordKey)
                incomingExpIds.add(docId)
                val ref = expenseCollection(uid).document(docId)
                if (docId in existingExpIds) {
                    operations.add { batch -> batch.update(ref, ExpenseRemoteDoc.toUpdateMap(entry)) }
                } else {
                    operations.add { batch -> batch.set(ref, ExpenseRemoteDoc.toCreateMap(entry)) }
                }
            }
            if (deleteMissingRemote) {
                (existingExpIds - incomingExpIds).forEach { staleId ->
                    val ref = expenseCollection(uid).document(staleId)
                    operations.add { batch -> batch.delete(ref) }
                }
            }

            val incomingMaintIds = mutableSetOf<String>()
            maintenance.forEach { task ->
                val docId = sanitizeDocumentId(task.recordKey)
                incomingMaintIds.add(docId)
                val ref = maintenanceCollection(uid).document(docId)
                if (docId in existingMaintIds) {
                    operations.add { batch -> batch.update(ref, MaintenanceRemoteDoc.toUpdateMap(task)) }
                } else {
                    operations.add { batch -> batch.set(ref, MaintenanceRemoteDoc.toCreateMap(task)) }
                }
            }
            if (deleteMissingRemote) {
                (existingMaintIds - incomingMaintIds).forEach { staleId ->
                    val ref = maintenanceCollection(uid).document(staleId)
                    operations.add { batch -> batch.delete(ref) }
                }
            }

            val prefRef = preferencesDoc(uid)
            if (prefExists) {
                operations.add { batch -> batch.update(prefRef, VehiclePreferencesRemoteDoc.toUpdateMap(profile)) }
            } else {
                operations.add { batch -> batch.set(prefRef, VehiclePreferencesRemoteDoc.toCreateMap(profile)) }
            }

            operations.chunked(MAX_BATCH_OPS).forEach { chunk ->
                val batch = db.batch()
                chunk.forEach { op -> op(batch) }
                batch.commit().await()
            }

            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.WRITE, path)
            Result.failure(e)
        }
    }

    private suspend fun upsertSingleDocument(
        ref: DocumentReference,
        createMap: Map<String, Any>,
        updateMap: Map<String, Any>
    ) {
        val snapshot = ref.get().await()
        if (snapshot.exists()) {
            ref.update(updateMap).await()
        } else {
            ref.set(createMap).await()
        }
    }

    private fun sanitizeDocumentId(raw: String): String {
        val cleaned = raw.replace(Regex("[^a-zA-Z0-9_\\-]"), "_").take(128)
        return cleaned.ifBlank { "rec_${System.currentTimeMillis()}" }
    }

    private companion object {
        const val MAX_BATCH_OPS = 400
    }
}
