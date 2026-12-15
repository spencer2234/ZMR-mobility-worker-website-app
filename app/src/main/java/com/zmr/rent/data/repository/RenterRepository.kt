package com.zmr.rent.data.repository

import android.database.sqlite.SQLiteConstraintException
import com.zmr.rent.data.dao.RenterDao
import com.zmr.rent.data.entity.HoldReason
import com.zmr.rent.data.entity.RentalHistory
import com.zmr.rent.data.entity.Renter
import com.zmr.rent.data.entity.RenterWithVehicle
import com.zmr.rent.data.entity.RenterStatus
import com.zmr.rent.data.entity.Vehicle
import com.zmr.rent.data.entity.VehicleReturn
import com.zmr.rent.data.entity.VehicleWithRenter
import com.zmr.rent.data.session.Session
import com.zmr.rent.domain.IndiaTime
import com.zmr.rent.domain.RenterDetails
import com.zmr.rent.domain.RenterFieldError
import com.zmr.rent.domain.RenterValidator
import com.zmr.rent.domain.VehicleNumber
import kotlinx.coroutines.flow.Flow
import java.time.Clock

/** The outcome of trying to add or edit a renter. */
sealed interface SaveRenterResult {
    data class Saved(val renterId: Long) : SaveRenterResult
    data class Invalid(val errors: Set<RenterFieldError>) : SaveRenterResult
    data object NotFound : SaveRenterResult
}

/**
 * The only way the rest of the app reads or changes renters. Details are cleaned and
 * validated here as well as on the form, so no code path can save a bad record.
 */
class RenterRepository(
    private val renterDao: RenterDao,
    private val session: Session,
    private val clock: Clock,
) {
    fun observeRenters(): Flow<List<RenterWithVehicle>> = renterDao.observeAll()

    suspend fun getRenter(renterId: Long): RenterWithVehicle? = renterDao.findById(renterId)

    fun observeInventory(): Flow<List<VehicleWithRenter>> = renterDao.observeInventory()

    /** The vehicles a renter has given back, newest first. */
    suspend fun history(renterId: Long): List<RentalHistory> = renterDao.historyOfRenter(renterId)

    /** Adds a free vehicle to the inventory. Returns false when the number is invalid or already there. */
    suspend fun addVehicle(
        vehicleNumber: String,
        rcNumber: String,
        model: String = "",
        city: String = Vehicle.DEFAULT_CITY,
    ): Boolean {
        val number = VehicleNumber.normalize(vehicleNumber)
        if (!VehicleNumber.isValid(number) || renterDao.findVehicle(number) != null) return false
        renterDao.insertVehicle(Vehicle(0, number, null, VehicleNumber.normalize(rcNumber), model.trim(), city))
        return true
    }

    suspend fun addRenter(details: RenterDetails): SaveRenterResult {
        val clean = RenterValidator.clean(details)
        checkDetails(clean, renterId = null)?.let { return it }
        val returned = vehicleReturn(clean)

        val renter = Renter(
            name = clean.name,
            phone = clean.phone,
            startDate = clean.startDate,
            endDate = returned?.on ?: clean.endDate,
            rentDay = clean.startDate.dayOfWeek,
            weeklyRentPaise = requireNotNull(clean.weeklyRentPaise),
            status = clean.status,
            holdReason = clean.holdReason,
            createdBy = session.userName,
            createdAt = clock.millis(),
            customerType = clean.customerType,
            residualValuePaise = clean.residualValuePaise,
            pendingPaise = clean.pendingPaise,
            pendingChallans = clean.pendingChallans,
        )
        return saveGuardingVehicle {
            SaveRenterResult.Saved(
                renterDao.insertRenterWithVehicle(renter, clean.vehicleNumber, clean.rcNumber, clean.vehicleModel, clean.city, returned),
            )
        }
    }

    suspend fun updateRenter(renterId: Long, details: RenterDetails): SaveRenterResult {
        val existing = renterDao.findById(renterId) ?: return SaveRenterResult.NotFound
        val clean = RenterValidator.clean(details)
        val hasVehicle = renterDao.findVehicleOfRenter(renterId) != null
        // A renter who already gave their vehicle back keeps its number on the form; it may now
        // be someone else's, so it is only checked and linked if they start renting again.
        val keepVehicle = !hasVehicle && clean.isReturned
        checkDetails(clean, renterId, checkVehicle = !keepVehicle)?.let { return it }
        val returned = vehicleReturn(clean).takeIf { hasVehicle }
        // Renting again after a return: the end date set by that return no longer applies.
        val lastReturn = renterDao.historyOfRenter(renterId).firstOrNull()?.toDate.takeIf { !hasVehicle && !clean.isReturned }
        val endDate = returned?.on ?: clean.endDate.takeIf { it != lastReturn }

        // copy() keeps createdBy and createdAt: who first added the renter never changes.
        val renter = existing.renter.copy(
            name = clean.name,
            phone = clean.phone,
            startDate = clean.startDate,
            endDate = endDate,
            rentDay = clean.startDate.dayOfWeek,
            weeklyRentPaise = requireNotNull(clean.weeklyRentPaise),
            status = clean.status,
            holdReason = clean.holdReason,
            customerType = clean.customerType,
            residualValuePaise = clean.residualValuePaise,
            pendingPaise = clean.pendingPaise,
            pendingChallans = clean.pendingChallans,
        )
        return saveGuardingVehicle {
            renterDao.updateRenterWithVehicle(renter, clean.vehicleNumber, clean.rcNumber, clean.vehicleModel, clean.city, returned, keepVehicle)
            SaveRenterResult.Saved(renterId)
        }
    }

    /** Returns the problem that stops [details] being saved, or null when they are fine. */
    private suspend fun checkDetails(details: RenterDetails, renterId: Long?, checkVehicle: Boolean = true): SaveRenterResult? {
        val errors = RenterValidator.validate(details)
        if (errors.isNotEmpty()) return SaveRenterResult.Invalid(errors)
        if (!checkVehicle) return null

        val owner = renterDao.findRenterIdByVehicleNumber(details.vehicleNumber)
        if (owner != null && owner != renterId) return VEHICLE_TAKEN
        return null
    }

    /**
     * For a renter saved as returned: the vehicle comes back on their end date if that has
     * passed, otherwise today, and rent stops building up from then.
     */
    private fun vehicleReturn(details: RenterDetails): VehicleReturn? {
        if (!details.isReturned) return null
        val today = IndiaTime.today(clock)
        val on = minOf(details.endDate ?: today, today).coerceAtLeast(details.startDate)
        return VehicleReturn(on, session.userName, clock.millis())
    }

    private val RenterDetails.isReturned
        get() = status == RenterStatus.ON_HOLD && holdReason == HoldReason.RETURNED

    /**
     * The unique indices on the vehicles table are the real guard for "one vehicle, one renter".
     * If a save slips past the check above (two saves at once), the database still refuses it.
     */
    private suspend fun saveGuardingVehicle(save: suspend () -> SaveRenterResult): SaveRenterResult =
        try {
            save()
        } catch (e: SQLiteConstraintException) {
            VEHICLE_TAKEN
        }

    private companion object {
        val VEHICLE_TAKEN = SaveRenterResult.Invalid(setOf(RenterFieldError.VEHICLE_TAKEN))
    }
}
