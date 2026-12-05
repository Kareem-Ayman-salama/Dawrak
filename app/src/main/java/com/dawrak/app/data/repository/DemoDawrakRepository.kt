package com.dawrak.app.data.repository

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
import com.dawrak.app.data.model.Salon
import com.dawrak.app.data.model.StaffInvite
import com.dawrak.app.data.model.UserProfile
import com.dawrak.app.data.model.UserRole
import com.dawrak.app.domain.queue.AppointmentSlotEngine
import com.dawrak.app.domain.queue.BookingStateMachine
import com.dawrak.app.domain.queue.QueueCalculationEngine
import com.dawrak.app.domain.queue.ValidationOutcome
import com.dawrak.app.utils.CairoTimeUtils
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.update
import java.util.UUID

/**
 * Strictly isolated local Demo Mode repository pre-populated with Bo Gasser Barber (BG2026).
 * Never communicates with Firebase or bypasses production Firestore security rules.
 */
class DemoDawrakRepository : DawrakRepository {

    override val isDemoMode: Boolean = true

    companion object {
        const val DEMO_CUSTOMER_UID = "demo_customer_kareem"
        const val DEMO_OWNER_UID = "demo_owner_bo_gasser"
        const val DEMO_BARBER_UID = "demo_barber_ahmed"
        const val DEMO_SALON_ID = "salon_bo_gasser"
        const val DEMO_SALON_CODE = "BG2026"
        const val BARBER_BO_GASSER_ID = "barber_bo_gasser"
        const val BARBER_AHMED_ID = "barber_ahmed"
        const val BARBER_MOHAMED_ID = "barber_mohamed"
    }

    private data class DemoState(
        val profiles: Map<String, UserProfile>,
        val salons: Map<String, Salon>,
        val savedSalonIdsByUser: Map<String, Set<String>>,
        val barbersBySalon: Map<String, List<Barber>>,
        val servicesBySalon: Map<String, List<BarberService>>,
        val bookings: List<Booking>,
        val queueStatesBySalon: Map<String, Map<String, BarberQueueState>>,
        val appointmentSlots: List<AppointmentSlot>,
        val staffInvites: List<StaffInvite>,
        val notificationsByUser: Map<String, List<DawrakNotification>>
    )

    private val state = MutableStateFlow(buildInitialDemoState())

    private fun buildInitialDemoState(): DemoState {
        val now = CairoTimeUtils.nowMillis()
        val today = CairoTimeUtils.dateKeyFromMillis(now)
        val oneMin = 60_000L

        val salon = Salon(
            id = DEMO_SALON_ID,
            salonCode = DEMO_SALON_CODE,
            nameEn = "Bo Gasser Barber",
            nameAr = "بوجاسر",
            address = "المعادي، شارع 9، القاهرة — Maadi St 9, Cairo",
            contactPhone = "0100-555-2026",
            ownerId = DEMO_OWNER_UID,
            staffUids = listOf(DEMO_OWNER_UID, DEMO_BARBER_UID),
            open = true,
            disabled = false,
            openHour = 10,
            openMinute = 0,
            closeHour = 23,
            closeMinute = 30,
            workingDays = listOf(1, 2, 3, 4, 5, 6, 7),
            barberCount = 3,
            ticketSequence = 15L
        )

        val services = listOf(
            BarberService(
                id = "svc_haircut",
                salonId = DEMO_SALON_ID,
                ownerId = DEMO_OWNER_UID,
                nameEn = "Haircut",
                nameAr = "حلاقة شعر",
                durationMinutes = 20,
                priceEgp = 100,
                active = true,
                eligibleBarberIds = listOf(BARBER_BO_GASSER_ID, BARBER_AHMED_ID, BARBER_MOHAMED_ID)
            ),
            BarberService(
                id = "svc_beard",
                salonId = DEMO_SALON_ID,
                ownerId = DEMO_OWNER_UID,
                nameEn = "Beard Trim",
                nameAr = "تحديد دقن",
                durationMinutes = 10,
                priceEgp = 50,
                active = true,
                eligibleBarberIds = listOf(BARBER_BO_GASSER_ID, BARBER_AHMED_ID, BARBER_MOHAMED_ID)
            ),
            BarberService(
                id = "svc_hair_beard",
                salonId = DEMO_SALON_ID,
                ownerId = DEMO_OWNER_UID,
                nameEn = "Haircut & Beard",
                nameAr = "شعر ودقن",
                durationMinutes = 30,
                priceEgp = 140,
                active = true,
                eligibleBarberIds = listOf(BARBER_BO_GASSER_ID, BARBER_AHMED_ID, BARBER_MOHAMED_ID)
            ),
            BarberService(
                id = "svc_full",
                salonId = DEMO_SALON_ID,
                ownerId = DEMO_OWNER_UID,
                nameEn = "Full Service",
                nameAr = "باقة كاملة (شعر + دقن + تنظيف)",
                durationMinutes = 45,
                priceEgp = 200,
                active = true,
                eligibleBarberIds = listOf(BARBER_BO_GASSER_ID, BARBER_AHMED_ID)
            )
        )

        val allSvcIds = services.map { it.id }
        val barbers = listOf(
            Barber(
                id = BARBER_BO_GASSER_ID,
                salonId = DEMO_SALON_ID,
                ownerId = DEMO_OWNER_UID,
                name = "Bo Gasser",
                nameAr = "بوجاسر",
                staffUid = DEMO_OWNER_UID,
                active = true,
                available = true,
                paused = false,
                openHour = 10,
                openMinute = 0,
                closeHour = 23,
                closeMinute = 30,
                hasBreak = false,
                assignedServiceIds = allSvcIds,
                avatarInitials = "BG"
            ),
            Barber(
                id = BARBER_AHMED_ID,
                salonId = DEMO_SALON_ID,
                ownerId = DEMO_OWNER_UID,
                name = "Ahmed",
                nameAr = "أحمد",
                staffUid = DEMO_BARBER_UID,
                active = true,
                available = true,
                paused = false,
                openHour = 10,
                openMinute = 0,
                closeHour = 23,
                closeMinute = 0,
                hasBreak = false,
                assignedServiceIds = allSvcIds,
                avatarInitials = "AH"
            ),
            Barber(
                id = BARBER_MOHAMED_ID,
                salonId = DEMO_SALON_ID,
                ownerId = DEMO_OWNER_UID,
                name = "Mohamed",
                nameAr = "محمد",
                staffUid = "",
                active = true,
                available = true,
                paused = false,
                openHour = 11,
                openMinute = 0,
                closeHour = 23,
                closeMinute = 0,
                hasBreak = false,
                assignedServiceIds = listOf("svc_haircut", "svc_beard", "svc_hair_beard"),
                avatarInitials = "MO"
            )
        )

        // Upcoming appointment 2 hours from now (aligned to 15 min)
        val upcomingApptStart = ((now + 120 * oneMin) / (15 * oneMin)) * (15 * oneMin)
        val apptSlotKey = "${BARBER_AHMED_ID}_${today}_${((upcomingApptStart / oneMin) % (24 * 60)).toInt()}"

        val initialBookings = listOf(
            // Active IN_PROGRESS service on Bo Gasser (started 10 min ago, 20 min haircut => 10 min left)
            Booking(
                id = "bk_demo_11",
                ticketNumber = "A-011",
                salonId = DEMO_SALON_ID,
                salonNameEn = salon.nameEn,
                salonNameAr = salon.nameAr,
                barberId = BARBER_BO_GASSER_ID,
                barberName = "بوجاسر",
                customerId = "demo_guest_omar",
                customerDisplayName = "عمر حسن",
                salonOwnerId = DEMO_OWNER_UID,
                salonStaffUids = salon.staffUids,
                serviceId = "svc_haircut",
                serviceNameEn = "Haircut",
                serviceNameAr = "حلاقة شعر",
                bookingType = BookingType.LIVE_QUEUE.name,
                bookingSource = BookingSource.APP.name,
                status = BookingStatus.IN_PROGRESS.name,
                queueOrder = 11L,
                serviceDurationSnapshot = 20,
                servicePriceSnapshot = 100,
                checkInMillis = now - 15 * oneMin,
                actualStartMillis = now - 10 * oneMin
            ),
            // Waiting #1 on Bo Gasser (Walk-in customer)
            Booking(
                id = "bk_demo_12",
                ticketNumber = "A-012",
                salonId = DEMO_SALON_ID,
                salonNameEn = salon.nameEn,
                salonNameAr = salon.nameAr,
                barberId = BARBER_BO_GASSER_ID,
                barberName = "بوجاسر",
                customerId = "walkin_12",
                customerDisplayName = "عميل صالون — مصطفى",
                salonOwnerId = DEMO_OWNER_UID,
                salonStaffUids = salon.staffUids,
                serviceId = "svc_haircut",
                serviceNameEn = "Haircut",
                serviceNameAr = "حلاقة شعر",
                bookingType = BookingType.WALK_IN.name,
                bookingSource = BookingSource.WALK_IN.name,
                status = BookingStatus.CHECKED_IN.name,
                queueOrder = 12L,
                serviceDurationSnapshot = 20,
                servicePriceSnapshot = 100,
                checkInMillis = now - 8 * oneMin,
                notes = "حضور مباشر بالمحل"
            ),
            // Waiting #2 on Bo Gasser
            Booking(
                id = "bk_demo_13",
                ticketNumber = "A-013",
                salonId = DEMO_SALON_ID,
                salonNameEn = salon.nameEn,
                salonNameAr = salon.nameAr,
                barberId = BARBER_BO_GASSER_ID,
                barberName = "بوجاسر",
                customerId = "demo_guest_youssef",
                customerDisplayName = "يوسف طارق",
                salonOwnerId = DEMO_OWNER_UID,
                salonStaffUids = salon.staffUids,
                serviceId = "svc_hair_beard",
                serviceNameEn = "Haircut & Beard",
                serviceNameAr = "شعر ودقن",
                bookingType = BookingType.LIVE_QUEUE.name,
                bookingSource = BookingSource.APP.name,
                status = BookingStatus.WAITING.name,
                queueOrder = 13L,
                serviceDurationSnapshot = 30,
                servicePriceSnapshot = 140
            ),
            // Demo Customer's own active ticket A-015 on Bo Gasser (3 ahead: A-011 active, A-012, A-013)
            Booking(
                id = "bk_demo_15",
                ticketNumber = "A-015",
                salonId = DEMO_SALON_ID,
                salonNameEn = salon.nameEn,
                salonNameAr = salon.nameAr,
                barberId = BARBER_BO_GASSER_ID,
                barberName = "بوجاسر",
                customerId = DEMO_CUSTOMER_UID,
                customerDisplayName = "كريم محمود",
                salonOwnerId = DEMO_OWNER_UID,
                salonStaffUids = salon.staffUids,
                serviceId = "svc_haircut",
                serviceNameEn = "Haircut",
                serviceNameAr = "حلاقة شعر",
                bookingType = BookingType.LIVE_QUEUE.name,
                bookingSource = BookingSource.APP.name,
                status = BookingStatus.WAITING.name,
                queueOrder = 15L,
                serviceDurationSnapshot = 20,
                servicePriceSnapshot = 100
            ),
            // Upcoming appointment on Ahmed
            Booking(
                id = "bk_demo_appt_1",
                ticketNumber = "M-004",
                salonId = DEMO_SALON_ID,
                salonNameEn = salon.nameEn,
                salonNameAr = salon.nameAr,
                barberId = BARBER_AHMED_ID,
                barberName = "أحمد",
                customerId = DEMO_CUSTOMER_UID,
                customerDisplayName = "كريم محمود",
                salonOwnerId = DEMO_OWNER_UID,
                salonStaffUids = salon.staffUids,
                serviceId = "svc_hair_beard",
                serviceNameEn = "Haircut & Beard",
                serviceNameAr = "شعر ودقن",
                bookingType = BookingType.APPOINTMENT.name,
                bookingSource = BookingSource.APP.name,
                status = BookingStatus.RESERVED.name,
                queueOrder = 100L,
                serviceDurationSnapshot = 30,
                servicePriceSnapshot = 140,
                scheduledStartMillis = upcomingApptStart,
                estimatedStartMillis = upcomingApptStart,
                slotKey = apptSlotKey
            ),
            // Waiting on Ahmed
            Booking(
                id = "bk_demo_14",
                ticketNumber = "A-014",
                salonId = DEMO_SALON_ID,
                salonNameEn = salon.nameEn,
                salonNameAr = salon.nameAr,
                barberId = BARBER_AHMED_ID,
                barberName = "أحمد",
                customerId = "demo_guest_ali",
                customerDisplayName = "علي سعيد",
                salonOwnerId = DEMO_OWNER_UID,
                salonStaffUids = salon.staffUids,
                serviceId = "svc_beard",
                serviceNameEn = "Beard Trim",
                serviceNameAr = "تحديد دقن",
                bookingType = BookingType.LIVE_QUEUE.name,
                bookingSource = BookingSource.APP.name,
                status = BookingStatus.WAITING.name,
                queueOrder = 14L,
                serviceDurationSnapshot = 10,
                servicePriceSnapshot = 50
            ),
            // Completed bookings today for revenue & history
            Booking(
                id = "bk_demo_09",
                ticketNumber = "A-009",
                salonId = DEMO_SALON_ID,
                salonNameEn = salon.nameEn,
                salonNameAr = salon.nameAr,
                barberId = BARBER_BO_GASSER_ID,
                barberName = "بوجاسر",
                customerId = DEMO_CUSTOMER_UID,
                customerDisplayName = "كريم محمود",
                salonOwnerId = DEMO_OWNER_UID,
                salonStaffUids = salon.staffUids,
                serviceId = "svc_full",
                serviceNameEn = "Full Service",
                serviceNameAr = "باقة كاملة (شعر + دقن + تنظيف)",
                bookingType = BookingType.LIVE_QUEUE.name,
                bookingSource = BookingSource.APP.name,
                status = BookingStatus.COMPLETED.name,
                queueOrder = 9L,
                serviceDurationSnapshot = 45,
                servicePriceSnapshot = 200,
                actualStartMillis = now - 95 * oneMin,
                actualEndMillis = now - 50 * oneMin
            ),
            Booking(
                id = "bk_demo_10",
                ticketNumber = "A-010",
                salonId = DEMO_SALON_ID,
                salonNameEn = salon.nameEn,
                salonNameAr = salon.nameAr,
                barberId = BARBER_MOHAMED_ID,
                barberName = "محمد",
                customerId = "demo_guest_hany",
                customerDisplayName = "هاني عادل",
                salonOwnerId = DEMO_OWNER_UID,
                salonStaffUids = salon.staffUids,
                serviceId = "svc_hair_beard",
                serviceNameEn = "Haircut & Beard",
                serviceNameAr = "شعر ودقن",
                bookingType = BookingType.WALK_IN.name,
                bookingSource = BookingSource.WALK_IN.name,
                status = BookingStatus.COMPLETED.name,
                queueOrder = 10L,
                serviceDurationSnapshot = 30,
                servicePriceSnapshot = 140,
                actualStartMillis = now - 70 * oneMin,
                actualEndMillis = now - 40 * oneMin
            )
        )

        val slots = listOf(
            AppointmentSlot(
                slotKey = apptSlotKey,
                salonId = DEMO_SALON_ID,
                barberId = BARBER_AHMED_ID,
                dateKey = today,
                startMillis = upcomingApptStart,
                endMillis = upcomingApptStart + 30 * oneMin,
                bookingId = "bk_demo_appt_1",
                active = true
            )
        )

        val queueStates = computeSalonQueueStates(salon, barbers, initialBookings, now)

        val profiles = mapOf(
            DEMO_CUSTOMER_UID to UserProfile(
                uid = DEMO_CUSTOMER_UID,
                userId = DEMO_CUSTOMER_UID,
                displayName = "كريم محمود",
                email = "kareem.demo@dawrak.eg",
                phone = "0101-234-5678",
                role = UserRole.CUSTOMER.name,
                preferredLanguage = "ar"
            ),
            DEMO_OWNER_UID to UserProfile(
                uid = DEMO_OWNER_UID,
                userId = DEMO_OWNER_UID,
                displayName = "بوجاسر (صاحب الصالون)",
                email = "owner.demo@dawrak.eg",
                phone = "0100-555-2026",
                role = UserRole.OWNER.name,
                preferredLanguage = "ar",
                managedSalonId = DEMO_SALON_ID,
                linkedBarberId = BARBER_BO_GASSER_ID
            ),
            DEMO_BARBER_UID to UserProfile(
                uid = DEMO_BARBER_UID,
                userId = DEMO_BARBER_UID,
                displayName = "أحمد (حلاق)",
                email = "ahmed.demo@dawrak.eg",
                phone = "0111-222-3344",
                role = UserRole.BARBER.name,
                preferredLanguage = "ar",
                managedSalonId = DEMO_SALON_ID,
                linkedBarberId = BARBER_AHMED_ID
            )
        )

        val initialNotifications = listOf(
            DawrakNotification(
                id = "notif_demo_1",
                userId = DEMO_CUSTOMER_UID,
                salonId = DEMO_SALON_ID,
                bookingId = "bk_demo_15",
                type = NotificationType.BOOKING_CONFIRMED.name,
                titleAr = "تم تأكيد دورك A-015",
                titleEn = "Ticket A-015 Confirmed",
                bodyAr = "أنت في طابور بوجاسر — قدامك 3 أشخاص، تابع الوقت المتوقع مباشرة.",
                bodyEn = "You are in Bo Gasser's queue with 3 customers ahead.",
                read = false,
                createdAtMillis = now - 5 * oneMin
            ),
            DawrakNotification(
                id = "notif_demo_2",
                userId = DEMO_CUSTOMER_UID,
                salonId = DEMO_SALON_ID,
                bookingId = "bk_demo_appt_1",
                type = NotificationType.APPOINTMENT_REMINDER.name,
                titleAr = "تذكير بموعدك القادم",
                titleEn = "Upcoming Appointment Reminder",
                bodyAr = "لديك معاد شعر ودقن مع أحمد اليوم في بوجاسر.",
                bodyEn = "You have a Haircut & Beard appointment with Ahmed today at Bo Gasser Barber.",
                read = true,
                createdAtMillis = now - 25 * oneMin
            )
        )

        return DemoState(
            profiles = profiles,
            salons = mapOf(DEMO_SALON_ID to salon),
            savedSalonIdsByUser = mapOf(DEMO_CUSTOMER_UID to setOf(DEMO_SALON_ID)),
            barbersBySalon = mapOf(DEMO_SALON_ID to barbers),
            servicesBySalon = mapOf(DEMO_SALON_ID to services),
            bookings = initialBookings,
            queueStatesBySalon = mapOf(DEMO_SALON_ID to queueStates),
            appointmentSlots = slots,
            staffInvites = listOf(
                StaffInvite(
                    code = "INV-BG03",
                    salonId = DEMO_SALON_ID,
                    salonNameEn = salon.nameEn,
                    salonNameAr = salon.nameAr,
                    barberId = BARBER_MOHAMED_ID,
                    barberName = "محمد",
                    ownerId = DEMO_OWNER_UID,
                    targetEmail = "",
                    redeemed = false
                )
            ),
            notificationsByUser = mapOf(DEMO_CUSTOMER_UID to initialNotifications)
        )
    }

    private fun computeSalonQueueStates(
        salon: Salon,
        barbers: List<Barber>,
        bookings: List<Booking>,
        now: Long
    ): Map<String, BarberQueueState> {
        return barbers.associate { barber ->
            val barberBookings = bookings.filter { it.salonId == salon.id && it.barberId == barber.id }
            val calc = QueueCalculationEngine.calculateBarberQueue(barber, barberBookings, now)
            barber.id to calc.toBarberQueueState(salon.id, salon.ownerId, barber.paused, now)
        }
    }

    override fun observeUserProfile(uid: String): Flow<UserProfile?> =
        state.map { it.profiles[uid] }

    override suspend fun upsertUserProfile(profile: UserProfile): Result<UserProfile> {
        state.update { it.copy(profiles = it.profiles + (profile.uid to profile)) }
        return Result.success(profile)
    }

    override suspend fun redeemStaffInvite(
        uid: String,
        email: String,
        inviteCode: String,
        displayName: String
    ): Result<UserProfile> {
        val normalized = inviteCode.trim().uppercase()
        val invite = state.value.staffInvites.firstOrNull {
            it.code.equals(normalized, ignoreCase = true) && !it.redeemed
        } ?: return Result.failure(IllegalArgumentException("INVALID_INVITE_CODE"))

        val updatedProfile = UserProfile(
            uid = uid,
            userId = uid,
            displayName = displayName.ifBlank { invite.barberName },
            email = email,
            role = UserRole.BARBER.name,
            managedSalonId = invite.salonId,
            linkedBarberId = invite.barberId
        )
        state.update { s ->
            val updatedInvites = s.staffInvites.map {
                if (it.code == invite.code) it.copy(redeemed = true, redeemedByUid = uid) else it
            }
            val updatedSalons = s.salons.mapValues { (id, salon) ->
                if (id == invite.salonId) salon.copy(staffUids = (salon.staffUids + uid).distinct()) else salon
            }
            s.copy(
                profiles = s.profiles + (uid to updatedProfile),
                salons = updatedSalons,
                staffInvites = updatedInvites
            )
        }
        return Result.success(updatedProfile)
    }

    override fun observeSavedSalons(uid: String): Flow<List<Salon>> = state.map { s ->
        val ids = s.savedSalonIdsByUser[uid].orEmpty()
        ids.mapNotNull { s.salons[it] }
    }

    override suspend fun lookupSalonByCode(rawCode: String): Result<Salon> {
        val normalized = BookingStateMachine.normalizeSalonCode(rawCode)
        if (!BookingStateMachine.isValidSalonCodeFormat(normalized)) {
            return Result.failure(IllegalArgumentException("INVALID_SALON_CODE"))
        }
        val salon = state.value.salons.values.firstOrNull {
            it.salonCode.equals(normalized, ignoreCase = true)
        } ?: return Result.failure(NoSuchElementException("INVALID_SALON_CODE"))
        if (salon.disabled) return Result.failure(IllegalStateException("SALON_DISABLED"))
        return Result.success(salon)
    }

    override suspend fun addSavedSalon(uid: String, salon: Salon): Result<Unit> {
        val current = state.value.savedSalonIdsByUser[uid].orEmpty()
        if (current.contains(salon.id)) {
            return Result.failure(IllegalStateException("DUPLICATE_SALON"))
        }
        state.update { s ->
            s.copy(savedSalonIdsByUser = s.savedSalonIdsByUser + (uid to (current + salon.id)))
        }
        return Result.success(Unit)
    }

    override suspend fun removeSavedSalon(uid: String, salonId: String): Result<Unit> {
        state.update { s ->
            val current = s.savedSalonIdsByUser[uid].orEmpty()
            s.copy(savedSalonIdsByUser = s.savedSalonIdsByUser + (uid to (current - salonId)))
        }
        return Result.success(Unit)
    }

    override fun observeSalon(salonId: String): Flow<Salon?> = state.map { it.salons[salonId] }

    override fun observeSalonBarbers(salonId: String): Flow<List<Barber>> =
        state.map { it.barbersBySalon[salonId].orEmpty() }

    override fun observeSalonServices(salonId: String): Flow<List<BarberService>> =
        state.map { it.servicesBySalon[salonId].orEmpty() }

    override fun observeSalonQueueStates(salonId: String): Flow<List<BarberQueueState>> =
        state.map { it.queueStatesBySalon[salonId]?.values?.toList().orEmpty() }

    override fun observeAppointmentSlots(salonId: String, dateKey: String): Flow<List<AppointmentSlot>> =
        state.map { s -> s.appointmentSlots.filter { it.salonId == salonId && it.dateKey == dateKey && it.active } }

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
        val id = "salon_${UUID.randomUUID().toString().take(8)}"
        val code = CairoTimeUtils.generateUniqueSalonCode(nameEn)
        val salon = Salon(
            id = id,
            salonCode = code,
            nameEn = nameEn.trim(),
            nameAr = nameAr.trim(),
            address = address.trim(),
            contactPhone = contactPhone.trim(),
            ownerId = ownerId,
            staffUids = listOf(ownerId),
            open = true,
            openHour = openHour,
            closeHour = closeHour,
            workingDays = workingDays,
            barberCount = 1,
            imageUri = imageUri
        )
        val defaultBarber = Barber(
            id = "barber_${UUID.randomUUID().toString().take(6)}",
            salonId = id,
            ownerId = ownerId,
            name = nameEn.take(20),
            nameAr = nameAr.take(20),
            staffUid = ownerId,
            openHour = openHour,
            closeHour = closeHour,
            avatarInitials = nameEn.take(2).uppercase()
        )
        val services = initialServices.mapIndexed { idx, svc ->
            svc.copy(
                id = svc.id.ifBlank { "svc_${idx + 1}" },
                salonId = id,
                ownerId = ownerId,
                eligibleBarberIds = listOf(defaultBarber.id)
            )
        }
        val now = CairoTimeUtils.nowMillis()
        state.update { s ->
            val updatedOwner = (s.profiles[ownerId] ?: UserProfile(uid = ownerId, userId = ownerId, role = UserRole.OWNER.name))
                .copy(managedSalonId = id, linkedBarberId = defaultBarber.id)
            s.copy(
                profiles = s.profiles + (ownerId to updatedOwner),
                salons = s.salons + (id to salon),
                barbersBySalon = s.barbersBySalon + (id to listOf(defaultBarber)),
                servicesBySalon = s.servicesBySalon + (id to services),
                queueStatesBySalon = s.queueStatesBySalon + (id to computeSalonQueueStates(salon, listOf(defaultBarber), s.bookings, now))
            )
        }
        return Result.success(salon)
    }

    override suspend fun toggleSalonOpen(salonId: String, open: Boolean): Result<Unit> {
        val now = CairoTimeUtils.nowMillis()
        state.update { s ->
            val salon = s.salons[salonId] ?: return Result.failure(NoSuchElementException("Salon not found"))
            val updatedSalon = salon.copy(open = open)
            var updatedNotifications = s.notificationsByUser
            if (!open) {
                val waitingCustomerIds = s.bookings
                    .filter { it.salonId == salonId && it.parsedStatus().isWaitingForService && it.bookingSource == BookingSource.APP.name }
                    .map { it.customerId }
                    .distinct()
                waitingCustomerIds.forEach { customerId ->
                    val list = updatedNotifications[customerId].orEmpty()
                    val notif = DawrakNotification(
                        id = "notif_${UUID.randomUUID().toString().take(8)}",
                        userId = customerId,
                        salonId = salonId,
                        type = NotificationType.SALON_CLOSED.name,
                        titleAr = "تم إغلاق ${salon.nameAr}",
                        titleEn = "${salon.nameEn} is now closed",
                        bodyAr = "الصالون أغلق استقبال الحجوزات الجديدة حالياً.",
                        bodyEn = "The salon has closed for new queue entries.",
                        read = false,
                        createdAtMillis = now
                    )
                    updatedNotifications = updatedNotifications + (customerId to (listOf(notif) + list))
                }
            }
            s.copy(
                salons = s.salons + (salonId to updatedSalon),
                notificationsByUser = updatedNotifications
            )
        }
        return Result.success(Unit)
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
        val salon = state.value.salons[salonId] ?: return Result.failure(NoSuchElementException("Salon not found"))
        val barberId = "barber_${UUID.randomUUID().toString().take(8)}"
        val barber = Barber(
            id = barberId,
            salonId = salonId,
            ownerId = ownerId,
            name = name.trim(),
            nameAr = nameAr.ifBlank { name }.trim(),
            staffEmail = staffEmail.trim(),
            openHour = openHour,
            closeHour = closeHour,
            assignedServiceIds = assignedServiceIds,
            avatarInitials = name.trim().take(2).uppercase()
        )
        val invite = StaffInvite(
            code = CairoTimeUtils.generateStaffInviteCode(),
            salonId = salonId,
            salonNameEn = salon.nameEn,
            salonNameAr = salon.nameAr,
            barberId = barberId,
            barberName = barber.nameAr,
            ownerId = ownerId,
            targetEmail = staffEmail.trim(),
            redeemed = false
        )
        val now = CairoTimeUtils.nowMillis()
        state.update { s ->
            val updatedBarbers = s.barbersBySalon[salonId].orEmpty() + barber
            val updatedSalon = salon.copy(barberCount = updatedBarbers.count { it.active })
            s.copy(
                salons = s.salons + (salonId to updatedSalon),
                barbersBySalon = s.barbersBySalon + (salonId to updatedBarbers),
                staffInvites = listOf(invite) + s.staffInvites,
                queueStatesBySalon = s.queueStatesBySalon + (salonId to computeSalonQueueStates(updatedSalon, updatedBarbers, s.bookings, now))
            )
        }
        return Result.success(barber to invite)
    }

    override suspend fun updateBarberStatus(
        salonId: String,
        barberId: String,
        active: Boolean?,
        available: Boolean,
        paused: Boolean
    ): Result<Unit> {
        val now = CairoTimeUtils.nowMillis()
        state.update { s ->
            val salon = s.salons[salonId] ?: return Result.failure(NoSuchElementException("Salon not found"))
            val updatedBarbers = s.barbersBySalon[salonId].orEmpty().map {
                if (it.id == barberId) it.copy(active = active ?: it.active, available = available, paused = paused) else it
            }
            val updatedSalon = salon.copy(barberCount = updatedBarbers.count { it.active })
            s.copy(
                salons = s.salons + (salonId to updatedSalon),
                barbersBySalon = s.barbersBySalon + (salonId to updatedBarbers),
                queueStatesBySalon = s.queueStatesBySalon + (salonId to computeSalonQueueStates(updatedSalon, updatedBarbers, s.bookings, now))
            )
        }
        return Result.success(Unit)
    }

    override suspend fun saveService(
        salonId: String,
        ownerId: String,
        service: BarberService
    ): Result<BarberService> {
        val svc = service.copy(
            id = service.id.ifBlank { "svc_${UUID.randomUUID().toString().take(8)}" },
            salonId = salonId,
            ownerId = ownerId
        )
        state.update { s ->
            val existing = s.servicesBySalon[salonId].orEmpty()
            val updated = if (existing.any { it.id == svc.id }) {
                existing.map { if (it.id == svc.id) svc else it }
            } else {
                existing + svc
            }
            s.copy(servicesBySalon = s.servicesBySalon + (salonId to updated))
        }
        return Result.success(svc)
    }

    override suspend fun toggleServiceActive(
        salonId: String,
        serviceId: String,
        active: Boolean
    ): Result<Unit> {
        state.update { s ->
            val updated = s.servicesBySalon[salonId].orEmpty().map {
                if (it.id == serviceId) it.copy(active = active) else it
            }
            s.copy(servicesBySalon = s.servicesBySalon + (salonId to updated))
        }
        return Result.success(Unit)
    }

    override fun observeStaffInvites(ownerId: String): Flow<List<StaffInvite>> =
        state.map { s -> s.staffInvites.filter { it.ownerId == ownerId } }

    override fun observeCustomerBookings(customerId: String): Flow<List<Booking>> =
        state.map { s -> s.bookings.filter { it.customerId == customerId }.sortedByDescending { it.queueOrder } }

    override fun observeSalonBookings(salonId: String, actorUid: String, isOwner: Boolean): Flow<List<Booking>> =
        state.map { s -> s.bookings.filter { it.salonId == salonId }.sortedBy { it.queueOrder } }

    override fun observeBooking(bookingId: String): Flow<Booking?> =
        state.map { s -> s.bookings.firstOrNull { it.id == bookingId } }

    override suspend fun joinLiveQueue(
        salon: Salon,
        barber: Barber,
        service: BarberService,
        customerId: String,
        customerName: String
    ): Result<Booking> {
        val s = state.value
        val latestSalon = s.salons[salon.id] ?: salon
        val latestBarber = s.barbersBySalon[salon.id].orEmpty().firstOrNull { it.id == barber.id } ?: barber

        val validation = BookingStateMachine.validateJoinLiveQueue(
            salon = latestSalon,
            barber = latestBarber,
            customerId = customerId,
            existingCustomerBookingsAtSalon = s.bookings.filter { it.customerId == customerId && it.salonId == salon.id }
        )
        if (validation is ValidationOutcome.Invalid) {
            return Result.failure(IllegalStateException(validation.error.name))
        }

        val now = CairoTimeUtils.nowMillis()
        val nextSeq = latestSalon.ticketSequence + 1L
        val ticketNo = CairoTimeUtils.formatTicketNumber(nextSeq, 'A')
        val bookingId = "bk_${UUID.randomUUID().toString().take(8)}"

        val (_, expectedStart) = QueueCalculationEngine.estimateWaitForNewCustomer(
            barber = latestBarber,
            barberBookings = s.bookings.filter { it.salonId == salon.id && it.barberId == barber.id },
            serviceDurationMinutes = service.durationMinutes,
            nowMillis = now
        )

        val newBooking = Booking(
            id = bookingId,
            ticketNumber = ticketNo,
            salonId = latestSalon.id,
            salonNameEn = latestSalon.nameEn,
            salonNameAr = latestSalon.nameAr,
            barberId = latestBarber.id,
            barberName = latestBarber.nameAr,
            customerId = customerId,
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

        val notif = DawrakNotification(
            id = "notif_${UUID.randomUUID().toString().take(8)}",
            userId = customerId,
            salonId = latestSalon.id,
            bookingId = bookingId,
            type = NotificationType.BOOKING_CONFIRMED.name,
            titleAr = "تم تأكيد دورك $ticketNo",
            titleEn = "Ticket $ticketNo Confirmed",
            bodyAr = "تم إضافتك لطابور ${latestBarber.nameAr} في ${latestSalon.nameAr}.",
            bodyEn = "You joined ${latestBarber.name}'s queue at ${latestSalon.nameEn}.",
            read = false,
            createdAtMillis = now
        )

        state.update { current ->
            val updatedSalon = latestSalon.copy(ticketSequence = nextSeq)
            val updatedBookings = current.bookings + newBooking
            val barbers = current.barbersBySalon[latestSalon.id].orEmpty()
            val prevNotifs = current.notificationsByUser[customerId].orEmpty()
            current.copy(
                salons = current.salons + (latestSalon.id to updatedSalon),
                bookings = updatedBookings,
                queueStatesBySalon = current.queueStatesBySalon + (latestSalon.id to computeSalonQueueStates(updatedSalon, barbers, updatedBookings, now)),
                notificationsByUser = current.notificationsByUser + (customerId to (listOf(notif) + prevNotifs))
            )
        }
        return Result.success(newBooking)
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
        val now = CairoTimeUtils.nowMillis()
        val s = state.value
        val latestSalon = s.salons[salon.id] ?: salon
        val latestBarber = s.barbersBySalon[salon.id].orEmpty().firstOrNull { it.id == barber.id } ?: barber

        val conflictCheck = AppointmentSlotEngine.hasConflict(
            barberId = latestBarber.id,
            startMillis = slotStartMillis,
            durationMinutes = service.durationMinutes,
            existingActiveSlots = s.appointmentSlots.filter { it.salonId == salon.id },
            barber = latestBarber,
            dateKey = dateKey,
            nowMillis = now
        )
        if (conflictCheck is ValidationOutcome.Invalid) {
            return Result.failure(IllegalStateException(conflictCheck.error.name))
        }

        val nextSeq = latestSalon.ticketSequence + 1L
        val ticketNo = CairoTimeUtils.formatTicketNumber(nextSeq, 'M')
        val bookingId = "bk_appt_${UUID.randomUUID().toString().take(8)}"

        val newBooking = Booking(
            id = bookingId,
            ticketNumber = ticketNo,
            salonId = latestSalon.id,
            salonNameEn = latestSalon.nameEn,
            salonNameAr = latestSalon.nameAr,
            barberId = latestBarber.id,
            barberName = latestBarber.nameAr,
            customerId = customerId,
            customerDisplayName = customerName,
            salonOwnerId = latestSalon.ownerId,
            salonStaffUids = latestSalon.staffUids,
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
            notes = notes,
            slotKey = slotKey
        )

        val newSlot = AppointmentSlot(
            slotKey = slotKey,
            salonId = latestSalon.id,
            barberId = latestBarber.id,
            dateKey = dateKey,
            startMillis = slotStartMillis,
            endMillis = slotStartMillis + service.durationMinutes * 60_000L,
            bookingId = bookingId,
            active = true
        )

        state.update { current ->
            val updatedSalon = latestSalon.copy(ticketSequence = nextSeq)
            val updatedBookings = current.bookings + newBooking
            val barbers = current.barbersBySalon[latestSalon.id].orEmpty()
            val notif = DawrakNotification(
                id = "notif_${UUID.randomUUID().toString().take(8)}",
                userId = customerId,
                salonId = latestSalon.id,
                bookingId = bookingId,
                type = NotificationType.BOOKING_CONFIRMED.name,
                titleAr = "تم حجز موعدك $ticketNo",
                titleEn = "Appointment $ticketNo Booked",
                bodyAr = "معادك مع ${latestBarber.nameAr} الساعة ${CairoTimeUtils.formatTime(slotStartMillis, true)}.",
                bodyEn = "Booked with ${latestBarber.name} at ${CairoTimeUtils.formatTime(slotStartMillis, false)}.",
                read = false,
                createdAtMillis = now
            )
            val prevNotifs = current.notificationsByUser[customerId].orEmpty()
            current.copy(
                salons = current.salons + (latestSalon.id to updatedSalon),
                bookings = updatedBookings,
                appointmentSlots = current.appointmentSlots + newSlot,
                queueStatesBySalon = current.queueStatesBySalon + (latestSalon.id to computeSalonQueueStates(updatedSalon, barbers, updatedBookings, now)),
                notificationsByUser = current.notificationsByUser + (customerId to (listOf(notif) + prevNotifs))
            )
        }
        return Result.success(newBooking)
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
        val now = CairoTimeUtils.nowMillis()
        val s = state.value
        val latestSalon = s.salons[salon.id] ?: salon
        val latestBarber = s.barbersBySalon[salon.id].orEmpty().firstOrNull { it.id == barber.id } ?: barber
        val nextSeq = latestSalon.ticketSequence + 1L
        val ticketNo = CairoTimeUtils.formatTicketNumber(nextSeq, 'W')
        val bookingId = "bk_walkin_${UUID.randomUUID().toString().take(8)}"

        val newBooking = Booking(
            id = bookingId,
            ticketNumber = ticketNo,
            salonId = latestSalon.id,
            salonNameEn = latestSalon.nameEn,
            salonNameAr = latestSalon.nameAr,
            barberId = latestBarber.id,
            barberName = latestBarber.nameAr,
            customerId = "walkin_$bookingId",
            customerDisplayName = customerName.ifBlank { "عميل صالون" },
            salonOwnerId = latestSalon.ownerId,
            salonStaffUids = latestSalon.staffUids,
            serviceId = service.id,
            serviceNameEn = service.nameEn,
            serviceNameAr = service.nameAr,
            bookingType = BookingType.WALK_IN.name,
            bookingSource = BookingSource.WALK_IN.name,
            status = BookingStatus.CHECKED_IN.name,
            queueOrder = nextSeq,
            serviceDurationSnapshot = service.durationMinutes,
            servicePriceSnapshot = service.priceEgp,
            checkInMillis = now,
            notes = notes
        )

        state.update { current ->
            val updatedSalon = latestSalon.copy(ticketSequence = nextSeq)
            val updatedBookings = current.bookings + newBooking
            val barbers = current.barbersBySalon[latestSalon.id].orEmpty()
            current.copy(
                salons = current.salons + (latestSalon.id to updatedSalon),
                bookings = updatedBookings,
                queueStatesBySalon = current.queueStatesBySalon + (latestSalon.id to computeSalonQueueStates(updatedSalon, barbers, updatedBookings, now))
            )
        }
        return Result.success(newBooking)
    }

    override suspend fun updateBookingStatus(
        booking: Booking,
        newStatus: BookingStatus,
        actorUid: String,
        actorRole: UserRole
    ): Result<Unit> {
        val now = CairoTimeUtils.nowMillis()
        val s = state.value
        val barberBookings = s.bookings.filter { it.salonId == booking.salonId && it.barberId == booking.barberId }
        val validation = BookingStateMachine.validateStatusTransition(booking, newStatus, barberBookings)
        if (validation is ValidationOutcome.Invalid) {
            return Result.failure(IllegalStateException(validation.error.name))
        }

        state.update { current ->
            val updatedBookings = current.bookings.map { b ->
                if (b.id != booking.id) b else b.copy(
                    status = newStatus.name,
                    checkInMillis = if (newStatus == BookingStatus.CHECKED_IN && b.checkInMillis == 0L) now else b.checkInMillis,
                    actualStartMillis = if (newStatus == BookingStatus.IN_PROGRESS) now else b.actualStartMillis,
                    actualEndMillis = if (newStatus == BookingStatus.COMPLETED) now else b.actualEndMillis
                )
            }

            val updatedSlots = if (newStatus == BookingStatus.CANCELLED || newStatus == BookingStatus.NO_SHOW) {
                current.appointmentSlots.map { slot ->
                    if (slot.bookingId == booking.id) slot.copy(active = false) else slot
                }
            } else current.appointmentSlots

            val salon = current.salons[booking.salonId]
            val barbers = current.barbersBySalon[booking.salonId].orEmpty()
            val updatedQueues = if (salon != null) {
                computeSalonQueueStates(salon, barbers, updatedBookings, now)
            } else emptyMap()

            // Dispatch in-app queue notifications (turn ready, approaching, 2 remaining, cancelled)
            var updatedNotifs = current.notificationsByUser
            fun pushNotif(uid: String, notif: DawrakNotification) {
                if (uid.startsWith("walkin_")) return
                val list = updatedNotifs[uid].orEmpty()
                updatedNotifs = updatedNotifs + (uid to (listOf(notif) + list))
            }

            if (newStatus == BookingStatus.CALLED || newStatus == BookingStatus.IN_PROGRESS) {
                pushNotif(
                    booking.customerId,
                    DawrakNotification(
                        id = "notif_${UUID.randomUUID().toString().take(8)}",
                        userId = booking.customerId,
                        salonId = booking.salonId,
                        bookingId = booking.id,
                        type = NotificationType.TURN_READY.name,
                        titleAr = "دورك دلوقتي! (${booking.ticketNumber})",
                        titleEn = "It's your turn now! (${booking.ticketNumber})",
                        bodyAr = "${booking.barberName} جاهز لاستقبالك الآن.",
                        bodyEn = "${booking.barberName} is ready for you now.",
                        read = false,
                        createdAtMillis = now
                    )
                )
            } else if (newStatus == BookingStatus.CANCELLED) {
                pushNotif(
                    booking.customerId,
                    DawrakNotification(
                        id = "notif_${UUID.randomUUID().toString().take(8)}",
                        userId = booking.customerId,
                        salonId = booking.salonId,
                        bookingId = booking.id,
                        type = NotificationType.BOOKING_CANCELLED.name,
                        titleAr = "تم إلغاء الحجز ${booking.ticketNumber}",
                        titleEn = "Booking ${booking.ticketNumber} Cancelled",
                        bodyAr = "تم إلغاء حجزك في ${booking.salonNameAr}.",
                        bodyEn = "Your booking at ${booking.salonNameEn} has been cancelled.",
                        read = false,
                        createdAtMillis = now
                    )
                )
            }

            // Notify waiting customers if someone is now next (0 or 1 ahead) or 2 ahead
            val barberQueue = updatedQueues[booking.barberId]
            barberQueue?.tickets?.forEach { ticket ->
                val targetBooking = updatedBookings.firstOrNull { it.id == ticket.bookingId }
                if (targetBooking != null && targetBooking.bookingSource == BookingSource.APP.name) {
                    if (ticket.customersAhead == 1 && newStatus == BookingStatus.COMPLETED) {
                        pushNotif(
                            targetBooking.customerId,
                            DawrakNotification(
                                id = "notif_${UUID.randomUUID().toString().take(8)}",
                                userId = targetBooking.customerId,
                                salonId = booking.salonId,
                                bookingId = targetBooking.id,
                                type = NotificationType.TURN_APPROACHING.name,
                                titleAr = "دورك قرب! (${targetBooking.ticketNumber})",
                                titleEn = "Your turn is approaching!",
                                bodyAr = "قدامك شخص واحد فقط عند ${booking.barberName}.",
                                bodyEn = "Only 1 customer ahead of you with ${booking.barberName}.",
                                read = false,
                                createdAtMillis = now
                            )
                        )
                    } else if (ticket.customersAhead == 2 && newStatus == BookingStatus.COMPLETED) {
                        pushNotif(
                            targetBooking.customerId,
                            DawrakNotification(
                                id = "notif_${UUID.randomUUID().toString().take(8)}",
                                userId = targetBooking.customerId,
                                salonId = booking.salonId,
                                bookingId = targetBooking.id,
                                type = NotificationType.TWO_CUSTOMERS_REMAINING.name,
                                titleAr = "قدامك شخصين فقط (${targetBooking.ticketNumber})",
                                titleEn = "2 customers remaining",
                                bodyAr = "ابدأ استعد للنزول — الوقت المتوقع ${ticket.estimatedWaitMinutes} دقيقة.",
                                bodyEn = "Get ready — estimated wait is ${ticket.estimatedWaitMinutes} min.",
                                read = false,
                                createdAtMillis = now
                            )
                        )
                    }
                }
            }

            current.copy(
                bookings = updatedBookings,
                appointmentSlots = updatedSlots,
                queueStatesBySalon = if (salon != null) current.queueStatesBySalon + (booking.salonId to updatedQueues) else current.queueStatesBySalon,
                notificationsByUser = updatedNotifs
            )
        }
        return Result.success(Unit)
    }

    override fun observeNotifications(uid: String): Flow<List<DawrakNotification>> =
        state.map { s -> s.notificationsByUser[uid].orEmpty().sortedByDescending { it.createdAtMillis } }

    override suspend fun markNotificationRead(uid: String, notificationId: String): Result<Unit> {
        state.update { s ->
            val updated = s.notificationsByUser[uid].orEmpty().map {
                if (it.id == notificationId) it.copy(read = true) else it
            }
            s.copy(notificationsByUser = s.notificationsByUser + (uid to updated))
        }
        return Result.success(Unit)
    }

    override suspend fun markAllNotificationsRead(uid: String): Result<Unit> {
        state.update { s ->
            val updated = s.notificationsByUser[uid].orEmpty().map { it.copy(read = true) }
            s.copy(notificationsByUser = s.notificationsByUser + (uid to updated))
        }
        return Result.success(Unit)
    }
}
