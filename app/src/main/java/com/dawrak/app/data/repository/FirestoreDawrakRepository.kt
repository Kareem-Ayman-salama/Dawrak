package com.dawrak.app.data.repository

import android.content.Context
import com.dawrak.app.data.firebase.FirebaseRuntimeGate
import com.dawrak.app.data.firebase.OperationType
import com.dawrak.app.data.firebase.handleFirestoreError
import com.dawrak.app.data.model.AppointmentSlot
import com.dawrak.app.data.model.Barber
import com.dawrak.app.data.model.BarberQueueState
import com.dawrak.app.data.model.BarberService
import com.dawrak.app.data.model.Booking
import com.dawrak.app.data.model.BookingSource
import com.dawrak.app.data.model.BookingStatus
import com.dawrak.app.data.model.BookingType
import com.dawrak.app.data.model.DawrakNotification
import com.dawrak.app.data.model.NotificationType
import com.dawrak.app.data.model.QueueTicketSummary
import com.dawrak.app.data.model.Salon
import com.dawrak.app.data.model.SavedSalonRef
import com.dawrak.app.data.model.StaffInvite
import com.dawrak.app.data.model.UserProfile
import com.dawrak.app.data.model.UserRole
import com.dawrak.app.domain.queue.AppointmentSlotEngine
import com.dawrak.app.domain.queue.BookingStateMachine
import com.dawrak.app.domain.queue.QueueCalculationEngine
import com.dawrak.app.domain.queue.ValidationOutcome
import com.dawrak.app.utils.CairoTimeUtils
import com.google.firebase.Firebase
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.auth.auth
import com.google.firebase.firestore.DocumentSnapshot
import com.google.firebase.firestore.FieldValue
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.FirebaseFirestoreException
import com.google.firebase.firestore.snapshots
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.emitAll
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.tasks.await
import java.util.UUID

/**
 * Production Firebase Cloud Firestore implementation using the provisioned named database ID,
 * lifecycle-aware snapshot listeners, atomic transactions, and strict Code-to-Rules parity.
 */
@OptIn(ExperimentalCoroutinesApi::class)
class FirestoreDawrakRepository(
    private val db: FirebaseFirestore,
    private val auth: FirebaseAuth = Firebase.auth
) : DawrakRepository {

    constructor(context: Context) : this(
        FirebaseFirestore.getInstance(
            FirebaseRuntimeGate.getDatabaseId(context).also { dbId ->
                require(dbId.isNotBlank()) {
                    "Firebase Firestore database ID is not configured in firestore_config.xml."
                }
            }
        )
    )

    override val isDemoMode: Boolean = false

    private fun requireUserId(): String =
        auth.currentUser?.uid
            ?: throw IllegalStateException("User must be signed in with Google before accessing Firestore.")

    private fun <T> Flow<T>.handleSnapshotErrors(op: OperationType, path: String, expectedUid: String? = null): Flow<T> =
        this.catch { error ->
            val firestoreError = generateSequence(error) { it.cause }
                .filterIsInstance<FirebaseFirestoreException>()
                .firstOrNull()
            if (firestoreError == null && error is CancellationException) throw error
            val exceptionToLog = firestoreError ?: (error as? Exception)
            if (exceptionToLog != null && (expectedUid == null || auth.currentUser?.uid == expectedUid)) {
                handleFirestoreError(exceptionToLog, op, path)
            }
            throw error
        }

    override fun observeUserProfile(uid: String): Flow<UserProfile?> = flow {
        if (uid.isBlank() || auth.currentUser?.uid != uid) {
            emit(null)
            return@flow
        }
        val path = "users/$uid"
        emitAll(
            db.collection("users").document(uid)
                .snapshots()
                .map { snap ->
                    if (snap.exists()) {
                        snap.toObject(UserProfile::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                    } else null
                }
                .handleSnapshotErrors(OperationType.GET, path, uid)
        )
    }

    override suspend fun upsertUserProfile(profile: UserProfile): Result<UserProfile> {
        var docPath = "users/${profile.uid}"
        return try {
            val uid = requireUserId()
            check(uid == profile.uid || profile.uid.isBlank()) { "Cross-user profile write blocked." }
            val ref = db.collection("users").document(uid)
            docPath = ref.path
            val snap = ref.get().await()
            if (!snap.exists()) {
                val payload = mapOf(
                    "userId" to uid,
                    "displayName" to profile.displayName.trim().take(80).ifBlank { "Dawrak User" },
                    "email" to profile.email.trim().take(120),
                    "phone" to profile.phone.trim().take(30),
                    "role" to profile.role,
                    "preferredLanguage" to profile.preferredLanguage,
                    "managedSalonId" to profile.managedSalonId,
                    "linkedBarberId" to profile.linkedBarberId,
                    "createdAt" to FieldValue.serverTimestamp(),
                    "updatedAt" to FieldValue.serverTimestamp()
                )
                ref.set(payload).await()
            } else {
                val updates = mapOf(
                    "displayName" to profile.displayName.trim().take(80).ifBlank { "Dawrak User" },
                    "phone" to profile.phone.trim().take(30),
                    "role" to profile.role,
                    "preferredLanguage" to profile.preferredLanguage,
                    "managedSalonId" to profile.managedSalonId,
                    "linkedBarberId" to profile.linkedBarberId,
                    "updatedAt" to FieldValue.serverTimestamp()
                )
                ref.update(updates).await()
            }
            Result.success(profile.copy(uid = uid, userId = uid))
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.WRITE, docPath)
            Result.failure(e)
        }
    }

    override suspend fun redeemStaffInvite(
        uid: String,
        email: String,
        inviteCode: String,
        displayName: String
    ): Result<UserProfile> {
        val normalized = inviteCode.trim().uppercase()
        val invitePath = "staffInvites/$normalized"
        return try {
            val authedUid = requireUserId()
            check(authedUid == uid)
            val inviteRef = db.collection("staffInvites").document(normalized)
            val inviteSnap = inviteRef.get().await()
            if (!inviteSnap.exists()) return Result.failure(IllegalArgumentException("INVALID_INVITE_CODE"))
            val invite = inviteSnap.toObject(StaffInvite::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                ?: return Result.failure(IllegalArgumentException("INVALID_INVITE_CODE"))
            if (invite.redeemed) return Result.failure(IllegalStateException("INVITE_ALREADY_USED"))

            val salonRef = db.collection("salons").document(invite.salonId)
            val barberRef = salonRef.collection("barbers").document(invite.barberId)

            db.runTransaction { tx ->
                val salonSnap = tx.get(salonRef)
                val existingStaff = (salonSnap.get("staffUids") as? List<*>)
                    ?.filterIsInstance<String>()
                    .orEmpty()
                val updatedStaff = (existingStaff + authedUid).distinct()

                tx.update(
                    inviteRef,
                    mapOf(
                        "redeemed" to true,
                        "redeemedByUid" to authedUid
                    )
                )
                tx.update(
                    salonRef,
                    mapOf(
                        "staffUids" to updatedStaff,
                        "lastRedeemedInviteCode" to normalized,
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                )
                tx.update(
                    barberRef,
                    mapOf(
                        "staffUid" to authedUid,
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                )
            }.await()

            val profile = UserProfile(
                uid = authedUid,
                userId = authedUid,
                displayName = displayName.ifBlank { invite.barberName },
                email = email,
                role = UserRole.BARBER.name,
                preferredLanguage = "ar",
                managedSalonId = invite.salonId,
                linkedBarberId = invite.barberId
            )
            upsertUserProfile(profile)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.WRITE, invitePath)
            Result.failure(e)
        }
    }

    override fun observeSavedSalons(uid: String): Flow<List<Salon>> = flow {
        if (uid.isBlank() || auth.currentUser?.uid != uid) {
            emit(emptyList())
            return@flow
        }
        val path = "users/$uid/savedSalons"
        emitAll(
            db.collection("users").document(uid).collection("savedSalons")
                .snapshots()
                .map { snap -> snap.toObjects(SavedSalonRef::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE) }
                .flatMapLatest { refs ->
                    if (refs.isEmpty()) {
                        flowOf(emptyList())
                    } else {
                        val salonFlows = refs.map { ref -> observeSalon(ref.salonId) }
                        combine(salonFlows) { array -> array.filterNotNull() }
                    }
                }
                .handleSnapshotErrors(OperationType.LIST, path, uid)
        )
    }

    override suspend fun lookupSalonByCode(rawCode: String): Result<Salon> {
        val code = BookingStateMachine.normalizeSalonCode(rawCode)
        val path = "salonCodes/$code"
        return try {
            requireUserId()
            if (!BookingStateMachine.isValidSalonCodeFormat(code)) {
                return Result.failure(IllegalArgumentException("INVALID_SALON_CODE"))
            }
            val codeSnap = db.collection("salonCodes").document(code).get().await()
            if (!codeSnap.exists()) {
                return Result.failure(NoSuchElementException("INVALID_SALON_CODE"))
            }
            val active = codeSnap.getBoolean("active") ?: false
            val salonId = codeSnap.getString("salonId").orEmpty()
            if (!active || salonId.isBlank()) {
                return Result.failure(IllegalStateException("SALON_DISABLED"))
            }
            val salonSnap = db.collection("salons").document(salonId).get().await()
            val salon = salonSnap.toObject(Salon::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                ?: return Result.failure(NoSuchElementException("INVALID_SALON_CODE"))
            if (salon.disabled) return Result.failure(IllegalStateException("SALON_DISABLED"))
            Result.success(salon)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.GET, path)
            Result.failure(e)
        }
    }

    override suspend fun addSavedSalon(uid: String, salon: Salon): Result<Unit> {
        val path = "users/$uid/savedSalons/${salon.id}"
        return try {
            val authedUid = requireUserId()
            check(authedUid == uid)
            val ref = db.collection("users").document(uid).collection("savedSalons").document(salon.id)
            if (ref.get().await().exists()) {
                return Result.failure(IllegalStateException("DUPLICATE_SALON"))
            }
            ref.set(
                mapOf(
                    "salonCode" to salon.salonCode,
                    "salonNameEn" to salon.nameEn,
                    "salonNameAr" to salon.nameAr,
                    "addedAt" to FieldValue.serverTimestamp()
                )
            ).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, path)
            Result.failure(e)
        }
    }

    override suspend fun removeSavedSalon(uid: String, salonId: String): Result<Unit> {
        val path = "users/$uid/savedSalons/$salonId"
        return try {
            val authedUid = requireUserId()
            check(authedUid == uid)
            db.collection("users").document(uid).collection("savedSalons").document(salonId).delete().await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.DELETE, path)
            Result.failure(e)
        }
    }

    override fun observeSalon(salonId: String): Flow<Salon?> = flow {
        if (salonId.isBlank() || auth.currentUser == null) {
            emit(null)
            return@flow
        }
        val path = "salons/$salonId"
        emitAll(
            db.collection("salons").document(salonId)
                .snapshots()
                .map { snap ->
                    if (snap.exists()) snap.toObject(Salon::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                    else null
                }
                .handleSnapshotErrors(OperationType.GET, path)
        )
    }

    override fun observeSalonBarbers(salonId: String): Flow<List<Barber>> = flow {
        if (salonId.isBlank() || auth.currentUser == null) {
            emit(emptyList())
            return@flow
        }
        val path = "salons/$salonId/barbers"
        emitAll(
            db.collection("salons").document(salonId).collection("barbers")
                .whereEqualTo("salonId", salonId)
                .snapshots()
                .map { snap -> snap.toObjects(Barber::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE) }
                .handleSnapshotErrors(OperationType.LIST, path)
        )
    }

    override fun observeSalonServices(salonId: String): Flow<List<BarberService>> = flow {
        if (salonId.isBlank() || auth.currentUser == null) {
            emit(emptyList())
            return@flow
        }
        val path = "salons/$salonId/services"
        emitAll(
            db.collection("salons").document(salonId).collection("services")
                .whereEqualTo("salonId", salonId)
                .snapshots()
                .map { snap -> snap.toObjects(BarberService::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE) }
                .handleSnapshotErrors(OperationType.LIST, path)
        )
    }

    override fun observeSalonQueueStates(salonId: String): Flow<List<BarberQueueState>> = flow {
        if (salonId.isBlank() || auth.currentUser == null) {
            emit(emptyList())
            return@flow
        }
        val path = "salons/$salonId/queueStates"
        emitAll(
            db.collection("salons").document(salonId).collection("queueStates")
                .whereEqualTo("salonId", salonId)
                .snapshots()
                .map { snap -> snap.toObjects(BarberQueueState::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE) }
                .handleSnapshotErrors(OperationType.LIST, path)
        )
    }

    override fun observeAppointmentSlots(salonId: String, dateKey: String): Flow<List<AppointmentSlot>> = flow {
        if (salonId.isBlank() || auth.currentUser == null) {
            emit(emptyList())
            return@flow
        }
        val path = "salons/$salonId/appointmentSlots"
        emitAll(
            db.collection("salons").document(salonId).collection("appointmentSlots")
                .whereEqualTo("salonId", salonId)
                .snapshots()
                .map { snap ->
                    snap.toObjects(AppointmentSlot::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                        .filter { it.active && it.dateKey == dateKey }
                }
                .handleSnapshotErrors(OperationType.LIST, path)
        )
    }

    override suspend fun createSalon(
        ownerId: String,
        nameEn: String,
        nameAr: String,
        address: String,
        contactPhone: String,
        openHour: Int,
        closeHour: Int,
        workingDays: List<Int>,
        imageUri: String,
        initialServices: List<BarberService>
    ): Result<Salon> {
        var path = "salons"
        return try {
            val uid = requireUserId()
            check(uid == ownerId)
            val salonId = "salon_${UUID.randomUUID().toString().replace("-", "").take(12)}"
            var claimedCode = ""

            // Atomic uniqueness claim on /salonCodes/{code}
            for (attempt in 0 until 5) {
                val candidate = CairoTimeUtils.generateUniqueSalonCode(nameEn)
                val codeRef = db.collection("salonCodes").document(candidate)
                val salonRef = db.collection("salons").document(salonId)
                path = codeRef.path
                val succeeded = db.runTransaction { tx ->
                    if (tx.get(codeRef).exists()) {
                        false
                    } else {
                        tx.set(
                            codeRef,
                            mapOf(
                                "salonId" to salonId,
                                "ownerId" to uid,
                                "active" to true,
                                "createdAt" to FieldValue.serverTimestamp()
                            )
                        )
                        tx.set(
                            salonRef,
                            mapOf(
                                "salonCode" to candidate,
                                "nameEn" to nameEn.trim().take(100),
                                "nameAr" to nameAr.trim().take(100),
                                "address" to address.trim().take(200),
                                "contactPhone" to contactPhone.trim().take(30),
                                "ownerId" to uid,
                                "staffUids" to listOf(uid),
                                "open" to true,
                                "disabled" to false,
                                "openHour" to openHour,
                                "openMinute" to 0,
                                "closeHour" to closeHour,
                                "closeMinute" to 0,
                                "workingDays" to workingDays,
                                "barberCount" to 1,
                                "ticketSequence" to 0L,
                                "imageUri" to imageUri.take(500),
                                "createdAt" to FieldValue.serverTimestamp(),
                                "updatedAt" to FieldValue.serverTimestamp()
                            )
                        )
                        true
                    }
                }.await()
                if (succeeded) {
                    claimedCode = candidate
                    break
                }
            }
            if (claimedCode.isBlank()) {
                return Result.failure(IllegalStateException("Could not claim unique salon code"))
            }

            // Create initial owner barber profile, empty queue state, and starter services
            val ownerBarberId = "barber_owner_${uid.take(8)}"
            val salonRef = db.collection("salons").document(salonId)
            val serviceIds = mutableListOf<String>()

            initialServices.forEachIndexed { idx, svc ->
                val svcId = "svc_${idx + 1}"
                serviceIds.add(svcId)
                salonRef.collection("services").document(svcId).set(
                    mapOf(
                        "salonId" to salonId,
                        "ownerId" to uid,
                        "nameEn" to svc.nameEn.take(80),
                        "nameAr" to svc.nameAr.take(80),
                        "durationMinutes" to svc.durationMinutes.coerceIn(5, 240),
                        "priceEgp" to svc.priceEgp.coerceIn(0, 50000),
                        "active" to true,
                        "eligibleBarberIds" to listOf(ownerBarberId),
                        "createdAt" to FieldValue.serverTimestamp(),
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                ).await()
            }

            salonRef.collection("barbers").document(ownerBarberId).set(
                mapOf(
                    "salonId" to salonId,
                    "ownerId" to uid,
                    "name" to nameEn.trim().take(40),
                    "nameAr" to nameAr.trim().take(40),
                    "staffUid" to uid,
                    "active" to true,
                    "available" to true,
                    "paused" to false,
                    "openHour" to openHour,
                    "openMinute" to 0,
                    "closeHour" to closeHour,
                    "closeMinute" to 0,
                    "hasBreak" to false,
                    "assignedServiceIds" to serviceIds,
                    "avatarInitials" to nameEn.trim().take(2).uppercase(),
                    "createdAt" to FieldValue.serverTimestamp(),
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            ).await()

            salonRef.collection("queueStates").document(ownerBarberId).set(
                mapOf(
                    "salonId" to salonId,
                    "ownerId" to uid,
                    "paused" to false,
                    "delayed" to false,
                    "activeBookingId" to "",
                    "activeTicketNumber" to "",
                    "activeStartMillis" to 0L,
                    "activeDurationMinutes" to 0,
                    "activeRemainingMinutes" to 0,
                    "waitingCount" to 0,
                    "estimatedWaitMinutesForNewJoiner" to 0,
                    "expectedStartMillisForNewJoiner" to CairoTimeUtils.nowMillis(),
                    "tickets" to emptyList<Map<String, Any>>(),
                    "lastUpdatedMillis" to CairoTimeUtils.nowMillis(),
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            ).await()

            // Link salon to owner's user profile
            db.collection("users").document(uid).update(
                mapOf(
                    "role" to UserRole.OWNER.name,
                    "managedSalonId" to salonId,
                    "linkedBarberId" to ownerBarberId,
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            ).await()

            Result.success(
                Salon(
                    id = salonId,
                    salonCode = claimedCode,
                    nameEn = nameEn.trim(),
                    nameAr = nameAr.trim(),
                    address = address.trim(),
                    contactPhone = contactPhone.trim(),
                    ownerId = uid,
                    staffUids = listOf(uid),
                    open = true,
                    openHour = openHour,
                    closeHour = closeHour,
                    workingDays = workingDays,
                    barberCount = 1,
                    imageUri = imageUri
                )
            )
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, path)
            Result.failure(e)
        }
    }

    override suspend fun toggleSalonOpen(salonId: String, open: Boolean): Result<Unit> {
        val path = "salons/$salonId"
        return try {
            requireUserId()
            db.collection("salons").document(salonId).update(
                mapOf("open" to open, "updatedAt" to FieldValue.serverTimestamp())
            ).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, path)
            Result.failure(e)
        }
    }

    override suspend fun addBarber(
        salonId: String,
        ownerId: String,
        name: String,
        nameAr: String,
        staffEmail: String,
        openHour: Int,
        closeHour: Int,
        assignedServiceIds: List<String>
    ): Result<Pair<Barber, StaffInvite>> {
        val path = "salons/$salonId/barbers"
        return try {
            val uid = requireUserId()
            check(uid == ownerId)
            val salonRef = db.collection("salons").document(salonId)
            val salonSnap = salonRef.get().await()
            val salon = salonSnap.toObject(Salon::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                ?: return Result.failure(NoSuchElementException("Salon not found"))

            val barberId = "barber_${UUID.randomUUID().toString().replace("-", "").take(10)}"
            val inviteCode = CairoTimeUtils.generateStaffInviteCode()
            val cleanName = name.trim().take(80)
            val cleanNameAr = nameAr.ifBlank { cleanName }.trim().take(80)

            salonRef.collection("barbers").document(barberId).set(
                mapOf(
                    "salonId" to salonId,
                    "ownerId" to uid,
                    "name" to cleanName,
                    "nameAr" to cleanNameAr,
                    "staffUid" to "",
                    "active" to true,
                    "available" to true,
                    "paused" to false,
                    "openHour" to openHour,
                    "openMinute" to 0,
                    "closeHour" to closeHour,
                    "closeMinute" to 0,
                    "hasBreak" to false,
                    "assignedServiceIds" to assignedServiceIds,
                    "avatarInitials" to cleanName.take(2).uppercase(),
                    "createdAt" to FieldValue.serverTimestamp(),
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            ).await()

            salonRef.collection("queueStates").document(barberId).set(
                mapOf(
                    "salonId" to salonId,
                    "ownerId" to uid,
                    "paused" to false,
                    "delayed" to false,
                    "activeBookingId" to "",
                    "activeTicketNumber" to "",
                    "activeStartMillis" to 0L,
                    "activeDurationMinutes" to 0,
                    "activeRemainingMinutes" to 0,
                    "waitingCount" to 0,
                    "estimatedWaitMinutesForNewJoiner" to 0,
                    "expectedStartMillisForNewJoiner" to CairoTimeUtils.nowMillis(),
                    "tickets" to emptyList<Map<String, Any>>(),
                    "lastUpdatedMillis" to CairoTimeUtils.nowMillis(),
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            ).await()

            db.collection("staffInvites").document(inviteCode).set(
                mapOf(
                    "salonId" to salonId,
                    "salonNameEn" to salon.nameEn,
                    "salonNameAr" to salon.nameAr,
                    "barberId" to barberId,
                    "barberName" to cleanNameAr,
                    "ownerId" to uid,
                    "targetEmail" to staffEmail.trim().take(120),
                    "redeemed" to false,
                    "redeemedByUid" to "",
                    "createdAt" to FieldValue.serverTimestamp()
                )
            ).await()

            salonRef.update(
                mapOf(
                    "barberCount" to FieldValue.increment(1),
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            ).await()

            val barber = Barber(
                id = barberId,
                salonId = salonId,
                ownerId = uid,
                name = cleanName,
                nameAr = cleanNameAr,
                openHour = openHour,
                closeHour = closeHour,
                assignedServiceIds = assignedServiceIds,
                avatarInitials = cleanName.take(2).uppercase()
            )
            val invite = StaffInvite(
                code = inviteCode,
                salonId = salonId,
                salonNameEn = salon.nameEn,
                salonNameAr = salon.nameAr,
                barberId = barberId,
                barberName = cleanNameAr,
                ownerId = uid,
                targetEmail = staffEmail.trim(),
                redeemed = false
            )
            Result.success(barber to invite)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, path)
            Result.failure(e)
        }
    }

    override suspend fun updateBarberStatus(
        salonId: String,
        barberId: String,
        active: Boolean?,
        available: Boolean,
        paused: Boolean
    ): Result<Unit> {
        val path = "salons/$salonId/barbers/$barberId"
        return try {
            requireUserId()
            val salonRef = db.collection("salons").document(salonId)
            val updates = buildMap<String, Any> {
                if (active != null) put("active", active)
                put("available", available)
                put("paused", paused)
                put("updatedAt", FieldValue.serverTimestamp())
            }
            salonRef.collection("barbers").document(barberId).update(updates).await()
            salonRef.collection("queueStates").document(barberId).update(
                mapOf(
                    "paused" to paused,
                    "lastUpdatedMillis" to CairoTimeUtils.nowMillis(),
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            ).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, path)
            Result.failure(e)
        }
    }

    override suspend fun saveService(
        salonId: String,
        ownerId: String,
        service: BarberService
    ): Result<BarberService> {
        val serviceId = service.id.ifBlank { "svc_${UUID.randomUUID().toString().replace("-", "").take(10)}" }
        val path = "salons/$salonId/services/$serviceId"
        return try {
            val uid = requireUserId()
            check(uid == ownerId)
            val ref = db.collection("salons").document(salonId).collection("services").document(serviceId)
            val exists = ref.get().await().exists()
            if (!exists) {
                ref.set(
                    mapOf(
                        "salonId" to salonId,
                        "ownerId" to uid,
                        "nameEn" to service.nameEn.trim().take(80),
                        "nameAr" to service.nameAr.trim().take(80),
                        "durationMinutes" to service.durationMinutes.coerceIn(5, 240),
                        "priceEgp" to service.priceEgp.coerceIn(0, 50000),
                        "active" to service.active,
                        "eligibleBarberIds" to service.eligibleBarberIds,
                        "createdAt" to FieldValue.serverTimestamp(),
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                ).await()
            } else {
                ref.update(
                    mapOf(
                        "nameEn" to service.nameEn.trim().take(80),
                        "nameAr" to service.nameAr.trim().take(80),
                        "durationMinutes" to service.durationMinutes.coerceIn(5, 240),
                        "priceEgp" to service.priceEgp.coerceIn(0, 50000),
                        "active" to service.active,
                        "eligibleBarberIds" to service.eligibleBarberIds,
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                ).await()
            }
            Result.success(service.copy(id = serviceId, salonId = salonId, ownerId = uid))
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.WRITE, path)
            Result.failure(e)
        }
    }

    override suspend fun toggleServiceActive(
        salonId: String,
        serviceId: String,
        active: Boolean
    ): Result<Unit> {
        val path = "salons/$salonId/services/$serviceId"
        return try {
            requireUserId()
            db.collection("salons").document(salonId).collection("services").document(serviceId).update(
                mapOf("active" to active, "updatedAt" to FieldValue.serverTimestamp())
            ).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, path)
            Result.failure(e)
        }
    }

    override fun observeStaffInvites(ownerId: String): Flow<List<StaffInvite>> = flow {
        if (ownerId.isBlank() || auth.currentUser?.uid != ownerId) {
            emit(emptyList())
            return@flow
        }
        val path = "staffInvites"
        emitAll(
            db.collection("staffInvites")
                .whereEqualTo("ownerId", ownerId)
                .snapshots()
                .map { snap -> snap.toObjects(StaffInvite::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE) }
                .handleSnapshotErrors(OperationType.LIST, path, ownerId)
        )
    }

    override fun observeCustomerBookings(customerId: String): Flow<List<Booking>> = flow {
        if (customerId.isBlank() || auth.currentUser?.uid != customerId) {
            emit(emptyList())
            return@flow
        }
        val path = "bookings"
        emitAll(
            db.collection("bookings")
                .whereEqualTo("customerId", customerId)
                .snapshots()
                .map { snap ->
                    snap.toObjects(Booking::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                        .sortedByDescending { it.queueOrder }
                }
                .handleSnapshotErrors(OperationType.LIST, path, customerId)
        )
    }

    override fun observeSalonBookings(salonId: String, actorUid: String, isOwner: Boolean): Flow<List<Booking>> = flow {
        if (salonId.isBlank() || actorUid.isBlank() || auth.currentUser?.uid != actorUid) {
            emit(emptyList())
            return@flow
        }
        val path = "bookings"
        val query = if (isOwner) {
            db.collection("bookings")
                .whereEqualTo("salonId", salonId)
                .whereEqualTo("salonOwnerId", actorUid)
        } else {
            db.collection("bookings")
                .whereEqualTo("salonId", salonId)
                .whereArrayContains("salonStaffUids", actorUid)
        }
        emitAll(
            query.snapshots()
                .map { snap ->
                    snap.toObjects(Booking::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                        .sortedBy { it.queueOrder }
                }
                .handleSnapshotErrors(OperationType.LIST, path, actorUid)
        )
    }

    override fun observeBooking(bookingId: String): Flow<Booking?> = flow {
        if (bookingId.isBlank() || auth.currentUser == null) {
            emit(null)
            return@flow
        }
        val path = "bookings/$bookingId"
        emitAll(
            db.collection("bookings").document(bookingId)
                .snapshots()
                .map { snap ->
                    if (snap.exists()) snap.toObject(Booking::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                    else null
                }
                .handleSnapshotErrors(OperationType.GET, path)
        )
    }

    override suspend fun joinLiveQueue(
        salon: Salon,
        barber: Barber,
        service: BarberService,
        customerId: String,
        customerName: String
    ): Result<Booking> {
        val path = "bookings"
        return try {
            val uid = requireUserId()
            check(uid == customerId)

            // Guard duplicate active bookings for this customer at this salon
            val existingMyBookings = db.collection("bookings")
                .whereEqualTo("customerId", uid)
                .get()
                .await()
                .toObjects(Booking::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                .filter { it.salonId == salon.id }

            val salonRef = db.collection("salons").document(salon.id)
            val latestSalon = salonRef.get().await()
                .toObject(Salon::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                ?: return Result.failure(NoSuchElementException("SALON_NOT_FOUND"))
            val latestBarber = salonRef.collection("barbers").document(barber.id).get().await()
                .toObject(Barber::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                ?: return Result.failure(NoSuchElementException("BARBER_NOT_FOUND"))

            val validation = BookingStateMachine.validateJoinLiveQueue(
                salon = latestSalon,
                barber = latestBarber,
                customerId = uid,
                existingCustomerBookingsAtSalon = existingMyBookings
            )
            if (validation is ValidationOutcome.Invalid) {
                return Result.failure(IllegalStateException(validation.error.name))
            }

            val now = CairoTimeUtils.nowMillis()
            val bookingId = "bk_${UUID.randomUUID().toString().replace("-", "").take(12)}"
            val bookingRef = db.collection("bookings").document(bookingId)
            val queueRef = salonRef.collection("queueStates").document(barber.id)

            val createdBooking = db.runTransaction { tx ->
                val salonSnap = tx.get(salonRef)
                val currentSeq = (salonSnap.get("ticketSequence") as? Number)?.toLong() ?: 0L
                val nextSeq = currentSeq + 1L
                val ticketNo = CairoTimeUtils.formatTicketNumber(nextSeq, 'A')

                val queueSnap = tx.get(queueRef)
                val existingQueue = if (queueSnap.exists()) {
                    queueSnap.toObject(BarberQueueState::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                } else null

                val currentTickets = existingQueue?.tickets.orEmpty()
                val activeRem = existingQueue?.activeRemainingMinutes ?: 0
                val prevWait = existingQueue?.estimatedWaitMinutesForNewJoiner ?: activeRem
                val expectedStart = now + prevWait * 60_000L
                val customersAhead = currentTickets.size + if (existingQueue?.activeBookingId?.isNotBlank() == true) 1 else 0

                val newSummary = QueueTicketSummary(
                    bookingId = bookingId,
                    ticketNumber = ticketNo,
                    status = BookingStatus.WAITING.name,
                    durationMinutes = service.durationMinutes,
                    queueOrder = nextSeq,
                    estimatedWaitMinutes = prevWait,
                    estimatedStartMillis = expectedStart,
                    customersAhead = customersAhead
                )
                val updatedTickets = currentTickets + newSummary
                val nextNewJoinerWait = prevWait + service.durationMinutes

                tx.update(
                    salonRef,
                    mapOf(
                        "ticketSequence" to nextSeq,
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                )

                val bookingPayload = mapOf(
                    "ticketNumber" to ticketNo,
                    "salonId" to latestSalon.id,
                    "salonNameEn" to latestSalon.nameEn,
                    "salonNameAr" to latestSalon.nameAr,
                    "barberId" to latestBarber.id,
                    "barberName" to latestBarber.nameAr,
                    "customerId" to uid,
                    "customerDisplayName" to customerName.trim().take(80),
                    "salonOwnerId" to latestSalon.ownerId,
                    "salonStaffUids" to latestSalon.staffUids,
                    "serviceId" to service.id,
                    "serviceNameEn" to service.nameEn,
                    "serviceNameAr" to service.nameAr,
                    "bookingType" to BookingType.LIVE_QUEUE.name,
                    "bookingSource" to BookingSource.APP.name,
                    "status" to BookingStatus.WAITING.name,
                    "queueOrder" to nextSeq,
                    "serviceDurationSnapshot" to service.durationMinutes,
                    "servicePriceSnapshot" to service.priceEgp,
                    "scheduledStartMillis" to 0L,
                    "estimatedStartMillis" to expectedStart,
                    "checkInMillis" to 0L,
                    "actualStartMillis" to 0L,
                    "actualEndMillis" to 0L,
                    "notes" to "",
                    "slotKey" to "",
                    "createdAt" to FieldValue.serverTimestamp(),
                    "updatedAt" to FieldValue.serverTimestamp()
                )
                tx.set(bookingRef, bookingPayload)

                val ticketMaps = updatedTickets.map { t ->
                    mapOf(
                        "bookingId" to t.bookingId,
                        "ticketNumber" to t.ticketNumber,
                        "status" to t.status,
                        "durationMinutes" to t.durationMinutes,
                        "queueOrder" to t.queueOrder,
                        "estimatedWaitMinutes" to t.estimatedWaitMinutes,
                        "estimatedStartMillis" to t.estimatedStartMillis,
                        "customersAhead" to t.customersAhead
                    )
                }

                tx.set(
                    queueRef,
                    mapOf(
                        "salonId" to latestSalon.id,
                        "ownerId" to latestSalon.ownerId,
                        "paused" to latestBarber.paused,
                        "delayed" to (existingQueue?.delayed ?: false),
                        "activeBookingId" to (existingQueue?.activeBookingId ?: ""),
                        "activeTicketNumber" to (existingQueue?.activeTicketNumber ?: ""),
                        "activeStartMillis" to (existingQueue?.activeStartMillis ?: 0L),
                        "activeDurationMinutes" to (existingQueue?.activeDurationMinutes ?: 0),
                        "activeRemainingMinutes" to activeRem,
                        "waitingCount" to updatedTickets.size,
                        "estimatedWaitMinutesForNewJoiner" to nextNewJoinerWait,
                        "expectedStartMillisForNewJoiner" to (now + nextNewJoinerWait * 60_000L),
                        "tickets" to ticketMaps,
                        "lastUpdatedMillis" to now,
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                )

                Booking(
                    id = bookingId,
                    ticketNumber = ticketNo,
                    salonId = latestSalon.id,
                    salonNameEn = latestSalon.nameEn,
                    salonNameAr = latestSalon.nameAr,
                    barberId = latestBarber.id,
                    barberName = latestBarber.nameAr,
                    customerId = uid,
                    customerDisplayName = customerName,
                    salonOwnerId = latestSalon.ownerId,
                    salonStaffUids = latestSalon.staffUids,
                    serviceId = service.id,
                    serviceNameEn = service.nameEn,
                    serviceNameAr = service.nameAr,
                    bookingType = BookingType.LIVE_QUEUE.name,
                    bookingSource = BookingSource.APP.name,
                    status = BookingStatus.WAITING.name,
                    queueOrder = nextSeq,
                    serviceDurationSnapshot = service.durationMinutes,
                    servicePriceSnapshot = service.priceEgp,
                    estimatedStartMillis = expectedStart
                )
            }.await()

            sendNotification(
                userId = uid,
                salonId = latestSalon.id,
                bookingId = bookingId,
                type = NotificationType.BOOKING_CONFIRMED,
                titleAr = "تم تأكيد دورك ${createdBooking.ticketNumber}",
                titleEn = "Ticket ${createdBooking.ticketNumber} Confirmed",
                bodyAr = "أنت الآن في طابور ${latestBarber.nameAr} في ${latestSalon.nameAr}.",
                bodyEn = "You joined ${latestBarber.name}'s queue at ${latestSalon.nameEn}."
            )

            Result.success(createdBooking)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, path)
            Result.failure(e)
        }
    }

    override suspend fun bookAppointment(
        salon: Salon,
        barber: Barber,
        service: BarberService,
        customerId: String,
        customerName: String,
        dateKey: String,
        slotStartMillis: Long,
        slotKey: String,
        source: BookingSource,
        notes: String
    ): Result<Booking> {
        val path = "salons/${salon.id}/appointmentSlots/$slotKey"
        return try {
            requireUserId()
            val now = CairoTimeUtils.nowMillis()
            val salonRef = db.collection("salons").document(salon.id)
            val existingSlots = salonRef.collection("appointmentSlots")
                .whereEqualTo("salonId", salon.id)
                .get()
                .await()
                .toObjects(AppointmentSlot::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                .filter { it.active }

            val conflictCheck = AppointmentSlotEngine.hasConflict(
                barberId = barber.id,
                startMillis = slotStartMillis,
                durationMinutes = service.durationMinutes,
                existingActiveSlots = existingSlots,
                barber = barber,
                dateKey = dateKey,
                nowMillis = now
            )
            if (conflictCheck is ValidationOutcome.Invalid) {
                return Result.failure(IllegalStateException(conflictCheck.error.name))
            }

            val bookingId = "bk_appt_${UUID.randomUUID().toString().replace("-", "").take(12)}"
            val bookingRef = db.collection("bookings").document(bookingId)
            val slotRef = salonRef.collection("appointmentSlots").document(slotKey)

            val created = db.runTransaction { tx ->
                if (tx.get(slotRef).exists() && (tx.get(slotRef).getBoolean("active") == true)) {
                    throw IllegalStateException("SLOT_CONFLICT")
                }
                val salonSnap = tx.get(salonRef)
                val nextSeq = ((salonSnap.get("ticketSequence") as? Number)?.toLong() ?: 0L) + 1L
                val ticketNo = CairoTimeUtils.formatTicketNumber(nextSeq, 'M')

                tx.update(
                    salonRef,
                    mapOf("ticketSequence" to nextSeq, "updatedAt" to FieldValue.serverTimestamp())
                )
                tx.set(
                    slotRef,
                    mapOf(
                        "salonId" to salon.id,
                        "barberId" to barber.id,
                        "dateKey" to dateKey,
                        "startMillis" to slotStartMillis,
                        "endMillis" to (slotStartMillis + service.durationMinutes * 60_000L),
                        "bookingId" to bookingId,
                        "active" to true,
                        "createdAt" to FieldValue.serverTimestamp()
                    )
                )
                tx.set(
                    bookingRef,
                    mapOf(
                        "ticketNumber" to ticketNo,
                        "salonId" to salon.id,
                        "salonNameEn" to salon.nameEn,
                        "salonNameAr" to salon.nameAr,
                        "barberId" to barber.id,
                        "barberName" to barber.nameAr,
                        "customerId" to customerId,
                        "customerDisplayName" to customerName.trim().take(80),
                        "salonOwnerId" to salon.ownerId,
                        "salonStaffUids" to salon.staffUids,
                        "serviceId" to service.id,
                        "serviceNameEn" to service.nameEn,
                        "serviceNameAr" to service.nameAr,
                        "bookingType" to BookingType.APPOINTMENT.name,
                        "bookingSource" to source.name,
                        "status" to BookingStatus.RESERVED.name,
                        "queueOrder" to (nextSeq + 1000L),
                        "serviceDurationSnapshot" to service.durationMinutes,
                        "servicePriceSnapshot" to service.priceEgp,
                        "scheduledStartMillis" to slotStartMillis,
                        "estimatedStartMillis" to slotStartMillis,
                        "checkInMillis" to 0L,
                        "actualStartMillis" to 0L,
                        "actualEndMillis" to 0L,
                        "notes" to notes.take(250),
                        "slotKey" to slotKey,
                        "createdAt" to FieldValue.serverTimestamp(),
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                )

                Booking(
                    id = bookingId,
                    ticketNumber = ticketNo,
                    salonId = salon.id,
                    salonNameEn = salon.nameEn,
                    salonNameAr = salon.nameAr,
                    barberId = barber.id,
                    barberName = barber.nameAr,
                    customerId = customerId,
                    customerDisplayName = customerName,
                    salonOwnerId = salon.ownerId,
                    salonStaffUids = salon.staffUids,
                    serviceId = service.id,
                    serviceNameEn = service.nameEn,
                    serviceNameAr = service.nameAr,
                    bookingType = BookingType.APPOINTMENT.name,
                    bookingSource = source.name,
                    status = BookingStatus.RESERVED.name,
                    queueOrder = nextSeq + 1000L,
                    serviceDurationSnapshot = service.durationMinutes,
                    servicePriceSnapshot = service.priceEgp,
                    scheduledStartMillis = slotStartMillis,
                    estimatedStartMillis = slotStartMillis,
                    slotKey = slotKey
                )
            }.await()

            Result.success(created)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, path)
            Result.failure(e)
        }
    }

    override suspend fun addWalkIn(
        salon: Salon,
        barber: Barber,
        service: BarberService,
        customerName: String,
        notes: String,
        actorUid: String,
        actorRole: UserRole
    ): Result<Booking> {
        val path = "bookings"
        return try {
            val uid = requireUserId()
            check(uid == actorUid)
            val now = CairoTimeUtils.nowMillis()
            val salonRef = db.collection("salons").document(salon.id)
            val bookingId = "bk_walkin_${UUID.randomUUID().toString().replace("-", "").take(12)}"
            val bookingRef = db.collection("bookings").document(bookingId)

            val created = db.runTransaction { tx ->
                val salonSnap = tx.get(salonRef)
                val nextSeq = ((salonSnap.get("ticketSequence") as? Number)?.toLong() ?: 0L) + 1L
                val ticketNo = CairoTimeUtils.formatTicketNumber(nextSeq, 'W')

                tx.update(
                    salonRef,
                    mapOf("ticketSequence" to nextSeq, "updatedAt" to FieldValue.serverTimestamp())
                )
                tx.set(
                    bookingRef,
                    mapOf(
                        "ticketNumber" to ticketNo,
                        "salonId" to salon.id,
                        "salonNameEn" to salon.nameEn,
                        "salonNameAr" to salon.nameAr,
                        "barberId" to barber.id,
                        "barberName" to barber.nameAr,
                        "customerId" to "walkin_$bookingId",
                        "customerDisplayName" to customerName.trim().ifBlank { "عميل صالون" }.take(80),
                        "salonOwnerId" to salon.ownerId,
                        "salonStaffUids" to salon.staffUids,
                        "serviceId" to service.id,
                        "serviceNameEn" to service.nameEn,
                        "serviceNameAr" to service.nameAr,
                        "bookingType" to BookingType.WALK_IN.name,
                        "bookingSource" to BookingSource.WALK_IN.name,
                        "status" to BookingStatus.CHECKED_IN.name,
                        "queueOrder" to nextSeq,
                        "serviceDurationSnapshot" to service.durationMinutes,
                        "servicePriceSnapshot" to service.priceEgp,
                        "scheduledStartMillis" to 0L,
                        "estimatedStartMillis" to now,
                        "checkInMillis" to now,
                        "actualStartMillis" to 0L,
                        "actualEndMillis" to 0L,
                        "notes" to notes.take(250),
                        "slotKey" to "",
                        "createdAt" to FieldValue.serverTimestamp(),
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                )

                Booking(
                    id = bookingId,
                    ticketNumber = ticketNo,
                    salonId = salon.id,
                    salonNameEn = salon.nameEn,
                    salonNameAr = salon.nameAr,
                    barberId = barber.id,
                    barberName = barber.nameAr,
                    customerId = "walkin_$bookingId",
                    customerDisplayName = customerName.ifBlank { "عميل صالون" },
                    salonOwnerId = salon.ownerId,
                    salonStaffUids = salon.staffUids,
                    serviceId = service.id,
                    serviceNameEn = service.nameEn,
                    serviceNameAr = service.nameAr,
                    bookingType = BookingType.WALK_IN.name,
                    bookingSource = BookingSource.WALK_IN.name,
                    status = BookingStatus.CHECKED_IN.name,
                    queueOrder = nextSeq,
                    serviceDurationSnapshot = service.durationMinutes,
                    servicePriceSnapshot = service.priceEgp,
                    checkInMillis = now
                )
            }.await()

            recomputeAndPersistQueueState(salon, barber, uid, actorRole == UserRole.OWNER)
            Result.success(created)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, path)
            Result.failure(e)
        }
    }

    override suspend fun updateBookingStatus(
        booking: Booking,
        newStatus: BookingStatus,
        actorUid: String,
        actorRole: UserRole
    ): Result<Unit> {
        val path = "bookings/${booking.id}"
        return try {
            val uid = requireUserId()
            check(uid == actorUid)
            val now = CairoTimeUtils.nowMillis()
            val isCustomerSelfCancel = actorRole == UserRole.CUSTOMER && booking.customerId == uid && newStatus == BookingStatus.CANCELLED

            val updates = if (isCustomerSelfCancel) {
                mapOf(
                    "status" to BookingStatus.CANCELLED.name,
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            } else {
                // Verify barber concurrency & state transition
                val barberBookings = fetchSalonBookingsOnce(booking.salonId, uid, actorRole == UserRole.OWNER)
                    .filter { it.barberId == booking.barberId }
                val validation = BookingStateMachine.validateStatusTransition(booking, newStatus, barberBookings)
                if (validation is ValidationOutcome.Invalid) {
                    return Result.failure(IllegalStateException(validation.error.name))
                }
                buildMap<String, Any> {
                    put("status", newStatus.name)
                    put("updatedAt", FieldValue.serverTimestamp())
                    if (newStatus == BookingStatus.CHECKED_IN && booking.checkInMillis == 0L) put("checkInMillis", now)
                    if (newStatus == BookingStatus.IN_PROGRESS) put("actualStartMillis", now)
                    if (newStatus == BookingStatus.COMPLETED) put("actualEndMillis", now)
                }
            }

            db.collection("bookings").document(booking.id).update(updates).await()

            if (booking.slotKey.isNotBlank() && (newStatus == BookingStatus.CANCELLED || newStatus == BookingStatus.NO_SHOW)) {
                db.collection("salons").document(booking.salonId)
                    .collection("appointmentSlots").document(booking.slotKey)
                    .update("active", false)
                    .await()
            }

            val salonSnap = db.collection("salons").document(booking.salonId).get().await()
            val salon = salonSnap.toObject(Salon::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
            val barberSnap = db.collection("salons").document(booking.salonId)
                .collection("barbers").document(booking.barberId).get().await()
            val barber = barberSnap.toObject(Barber::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)

            if (salon != null && barber != null) {
                if (isCustomerSelfCancel) {
                    removeTicketFromQueueSummary(salon, barber, booking.id, now)
                } else {
                    recomputeAndPersistQueueState(salon, barber, uid, actorRole == UserRole.OWNER)
                }
            }

            if (booking.bookingSource == BookingSource.APP.name && (newStatus == BookingStatus.CALLED || newStatus == BookingStatus.IN_PROGRESS)) {
                sendNotification(
                    userId = booking.customerId,
                    salonId = booking.salonId,
                    bookingId = booking.id,
                    type = NotificationType.TURN_READY,
                    titleAr = "دورك دلوقتي! (${booking.ticketNumber})",
                    titleEn = "It's your turn now! (${booking.ticketNumber})",
                    bodyAr = "${booking.barberName} جاهز لاستقبالك الآن.",
                    bodyEn = "${booking.barberName} is ready for you now."
                )
            }

            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, path)
            Result.failure(e)
        }
    }

    private suspend fun fetchSalonBookingsOnce(salonId: String, actorUid: String, isOwner: Boolean): List<Booking> {
        val query = if (isOwner) {
            db.collection("bookings")
                .whereEqualTo("salonId", salonId)
                .whereEqualTo("salonOwnerId", actorUid)
        } else {
            db.collection("bookings")
                .whereEqualTo("salonId", salonId)
                .whereArrayContains("salonStaffUids", actorUid)
        }
        return query.get().await().toObjects(Booking::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
    }

    private suspend fun recomputeAndPersistQueueState(
        salon: Salon,
        barber: Barber,
        actorUid: String,
        isOwner: Boolean
    ) {
        val now = CairoTimeUtils.nowMillis()
        val barberBookings = fetchSalonBookingsOnce(salon.id, actorUid, isOwner)
            .filter { it.barberId == barber.id }
        val calc = QueueCalculationEngine.calculateBarberQueue(barber, barberBookings, now)
        val queueState = calc.toBarberQueueState(salon.id, salon.ownerId, barber.paused, now)

        val ticketMaps = queueState.tickets.map { t ->
            mapOf(
                "bookingId" to t.bookingId,
                "ticketNumber" to t.ticketNumber,
                "status" to t.status,
                "durationMinutes" to t.durationMinutes,
                "queueOrder" to t.queueOrder,
                "estimatedWaitMinutes" to t.estimatedWaitMinutes,
                "estimatedStartMillis" to t.estimatedStartMillis,
                "customersAhead" to t.customersAhead
            )
        }

        db.collection("salons").document(salon.id)
            .collection("queueStates").document(barber.id)
            .set(
                mapOf(
                    "salonId" to salon.id,
                    "ownerId" to salon.ownerId,
                    "paused" to queueState.paused,
                    "delayed" to queueState.delayed,
                    "activeBookingId" to queueState.activeBookingId,
                    "activeTicketNumber" to queueState.activeTicketNumber,
                    "activeStartMillis" to queueState.activeStartMillis,
                    "activeDurationMinutes" to queueState.activeDurationMinutes,
                    "activeRemainingMinutes" to queueState.activeRemainingMinutes,
                    "waitingCount" to queueState.waitingCount,
                    "estimatedWaitMinutesForNewJoiner" to queueState.estimatedWaitMinutesForNewJoiner,
                    "expectedStartMillisForNewJoiner" to queueState.expectedStartMillisForNewJoiner,
                    "tickets" to ticketMaps,
                    "lastUpdatedMillis" to now,
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            ).await()
    }

    private suspend fun removeTicketFromQueueSummary(
        salon: Salon,
        barber: Barber,
        bookingId: String,
        now: Long
    ) {
        val queueRef = db.collection("salons").document(salon.id)
            .collection("queueStates").document(barber.id)
        db.runTransaction { tx ->
            val snap = tx.get(queueRef)
            if (!snap.exists()) return@runTransaction
            val existing = snap.toObject(BarberQueueState::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE) ?: return@runTransaction
            val filtered = existing.tickets.filterNot { it.bookingId == bookingId }
            var cumulativeWait = existing.activeRemainingMinutes
            val hasActive = existing.activeBookingId.isNotBlank() && existing.activeBookingId != bookingId
            val recalculated = filtered.mapIndexed { idx, t ->
                val updated = t.copy(
                    estimatedWaitMinutes = cumulativeWait,
                    estimatedStartMillis = now + cumulativeWait * 60_000L,
                    customersAhead = idx + if (hasActive) 1 else 0
                )
                cumulativeWait += t.durationMinutes
                updated
            }
            val ticketMaps = recalculated.map { t ->
                mapOf(
                    "bookingId" to t.bookingId,
                    "ticketNumber" to t.ticketNumber,
                    "status" to t.status,
                    "durationMinutes" to t.durationMinutes,
                    "queueOrder" to t.queueOrder,
                    "estimatedWaitMinutes" to t.estimatedWaitMinutes,
                    "estimatedStartMillis" to t.estimatedStartMillis,
                    "customersAhead" to t.customersAhead
                )
            }
            tx.update(
                queueRef,
                mapOf(
                    "waitingCount" to recalculated.size,
                    "estimatedWaitMinutesForNewJoiner" to cumulativeWait,
                    "expectedStartMillisForNewJoiner" to (now + cumulativeWait * 60_000L),
                    "tickets" to ticketMaps,
                    "lastUpdatedMillis" to now,
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            )
        }.await()
    }

    private suspend fun sendNotification(
        userId: String,
        salonId: String,
        bookingId: String,
        type: NotificationType,
        titleAr: String,
        titleEn: String,
        bodyAr: String,
        bodyEn: String
    ) {
        if (userId.isBlank() || userId.startsWith("walkin_")) return
        val notifId = "notif_${UUID.randomUUID().toString().replace("-", "").take(12)}"
        val path = "users/$userId/notifications/$notifId"
        try {
            db.collection("users").document(userId)
                .collection("notifications").document(notifId)
                .set(
                    mapOf(
                        "userId" to userId,
                        "salonId" to salonId,
                        "bookingId" to bookingId,
                        "type" to type.name,
                        "titleAr" to titleAr.take(120),
                        "titleEn" to titleEn.take(120),
                        "bodyAr" to bodyAr.take(300),
                        "bodyEn" to bodyEn.take(300),
                        "read" to false,
                        "createdAtMillis" to CairoTimeUtils.nowMillis(),
                        "createdAt" to FieldValue.serverTimestamp()
                    )
                ).await()
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, path)
        }
    }

    override fun observeNotifications(uid: String): Flow<List<DawrakNotification>> = flow {
        if (uid.isBlank() || auth.currentUser?.uid != uid) {
            emit(emptyList())
            return@flow
        }
        val path = "users/$uid/notifications"
        emitAll(
            db.collection("users").document(uid).collection("notifications")
                .snapshots()
                .map { snap ->
                    snap.toObjects(DawrakNotification::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                        .sortedByDescending { it.createdAtMillis }
                }
                .handleSnapshotErrors(OperationType.LIST, path, uid)
        )
    }

    override suspend fun markNotificationRead(uid: String, notificationId: String): Result<Unit> {
        val path = "users/$uid/notifications/$notificationId"
        return try {
            val authedUid = requireUserId()
            check(authedUid == uid)
            db.collection("users").document(uid).collection("notifications").document(notificationId)
                .update("read", true)
                .await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, path)
            Result.failure(e)
        }
    }

    override suspend fun markAllNotificationsRead(uid: String): Result<Unit> {
        val path = "users/$uid/notifications"
        return try {
            val authedUid = requireUserId()
            check(authedUid == uid)
            val docs = db.collection("users").document(uid).collection("notifications")
                .whereEqualTo("read", false)
                .get()
                .await()
            val batch = db.batch()
            docs.documents.forEach { batch.update(it.reference, "read", true) }
            batch.commit().await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, path)
            Result.failure(e)
        }
    }
}
