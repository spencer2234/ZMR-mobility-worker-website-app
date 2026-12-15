package com.zmr.rent.data.dao

import android.database.sqlite.SQLiteConstraintException
import androidx.room.Dao
import androidx.room.Insert
import androidx.room.Query
import androidx.room.Transaction
import androidx.room.Update
import com.zmr.rent.data.entity.RentalHistory
import com.zmr.rent.data.entity.Renter
import com.zmr.rent.data.entity.RenterWithVehicle
import com.zmr.rent.data.entity.Vehicle
import com.zmr.rent.data.entity.VehicleReturn
import com.zmr.rent.data.entity.VehicleWithRenter
import kotlinx.coroutines.flow.Flow

private const val SELECT_RENTER_WITH_VEHICLE = """
    SELECT r.*,
           v.id AS vehicle_id,
           v.vehicleNumber AS vehicle_vehicleNumber,
           v.renterId AS vehicle_renterId,
           v.rcNumber AS vehicle_rcNumber,
           v.model AS vehicle_model,
           v.city AS vehicle_city
    FROM renters r
    INNER JOIN vehicles v ON v.id = COALESCE(
        (SELECT c.id FROM vehicles c WHERE c.renterId = r.id),
        (SELECT h.vehicleId FROM rental_history h WHERE h.renterId = r.id ORDER BY h.toDate DESC, h.id DESC LIMIT 1)
    )
"""

/**
 * Renters and their vehicles. There is no delete method on purpose: a renter who leaves is
 * put on hold, so their history is kept.
 *
 * A renter is listed with the vehicle they have now or, once they have returned it, the last
 * vehicle they had (from rental_history). That vehicle may since be rented to someone else.
 */
@Dao
interface RenterDao {

    @Query("$SELECT_RENTER_WITH_VEHICLE ORDER BY r.name COLLATE NOCASE, r.id")
    fun observeAll(): Flow<List<RenterWithVehicle>>

    @Query("$SELECT_RENTER_WITH_VEHICLE ORDER BY r.name COLLATE NOCASE, r.id")
    suspend fun getAll(): List<RenterWithVehicle>

    @Query("$SELECT_RENTER_WITH_VEHICLE WHERE r.id = :renterId")
    suspend fun findById(renterId: Long): RenterWithVehicle?

    /** The renter a vehicle number is linked to, or null when the number is free or unknown. */
    @Query("SELECT renterId FROM vehicles WHERE vehicleNumber = :vehicleNumber")
    suspend fun findRenterIdByVehicleNumber(vehicleNumber: String): Long?

    /** Every vehicle, rented or free, for the Inventory screen. */
    @Query(
        """SELECT v.*, r.name AS renterName FROM vehicles v
           LEFT JOIN renters r ON r.id = v.renterId
           ORDER BY v.vehicleNumber""",
    )
    fun observeInventory(): Flow<List<VehicleWithRenter>>

    @Query("SELECT * FROM vehicles WHERE vehicleNumber = :vehicleNumber")
    suspend fun findVehicle(vehicleNumber: String): Vehicle?

    @Query("SELECT * FROM vehicles WHERE renterId = :renterId")
    suspend fun findVehicleOfRenter(renterId: Long): Vehicle?

    @Query("SELECT * FROM rental_history WHERE renterId = :renterId ORDER BY toDate DESC, id DESC")
    suspend fun historyOfRenter(renterId: Long): List<RentalHistory>

    @Insert
    suspend fun insertRenter(renter: Renter): Long

    @Insert
    suspend fun insertVehicle(vehicle: Vehicle): Long

    @Update
    suspend fun updateRenter(renter: Renter): Int

    @Update
    suspend fun updateVehicle(vehicle: Vehicle): Int

    /**
     * Saves a new renter and gives them their vehicle, or does neither. Returns the new renter id.
     * With [returned], the vehicle is given straight back (a rental entered after it ended).
     */
    @Transaction
    suspend fun insertRenterWithVehicle(
        renter: Renter,
        vehicleNumber: String,
        rcNumber: String = "",
        model: String = "",
        city: String = Vehicle.DEFAULT_CITY,
        returned: VehicleReturn? = null,
    ): Long {
        val renterId = insertRenter(renter)
        assignVehicle(renterId, vehicleNumber, rcNumber, model, city)
        returned?.let { returnVehicle(renter.copy(id = renterId), it) }
        return renterId
    }

    /**
     * Saves changes to a renter and their vehicle together, or neither. With [returned], the
     * renter's vehicle goes back to the inventory. With [keepVehicle] (a renter who already gave
     * theirs back) no vehicle is linked.
     */
    @Transaction
    suspend fun updateRenterWithVehicle(
        renter: Renter,
        vehicleNumber: String,
        rcNumber: String = "",
        model: String = "",
        city: String = Vehicle.DEFAULT_CITY,
        returned: VehicleReturn? = null,
        keepVehicle: Boolean = false,
    ) {
        updateRenter(renter)
        if (!keepVehicle) assignVehicle(renter.id, vehicleNumber, rcNumber, model, city)
        returned?.let { returnVehicle(renter, it) }
    }

    /**
     * The renter has given their vehicle back: it returns to the inventory, free for another
     * renter, and the rental is kept in rental_history. Does nothing if they have no vehicle.
     */
    @Transaction
    suspend fun returnVehicle(renter: Renter, returned: VehicleReturn) {
        val vehicle = findVehicleOfRenter(renter.id) ?: return
        // This rental began on the start date, or when their previous vehicle came back.
        val from = (historyOfRenter(renter.id).firstOrNull()?.toDate ?: renter.startDate)
            .coerceIn(renter.startDate, returned.on)
        updateVehicle(vehicle.copy(renterId = null))
        insertHistory(RentalHistory(0, renter.id, vehicle.id, vehicle.vehicleNumber, from, returned.on, returned.recordedBy, returned.recordedAt))
    }

    @Insert
    suspend fun insertHistory(history: RentalHistory): Long

    /**
     * Links [vehicleNumber] to the renter. A free inventory vehicle with that number is handed
     * over (the renter's previous vehicle goes back to the inventory); an unknown number either
     * corrects the renter's current plate or adds a new vehicle. A vehicle rented to someone
     * else is refused.
     */
    @Transaction
    suspend fun assignVehicle(renterId: Long, vehicleNumber: String, rcNumber: String, model: String, city: String) {
        val current = findVehicleOfRenter(renterId)
        val wanted = findVehicle(vehicleNumber)
        when {
            wanted == null && current == null ->
                insertVehicle(Vehicle(0, vehicleNumber, renterId, rcNumber, model, city))
            wanted == null -> updateVehicle(current!!.copy(vehicleNumber = vehicleNumber, rcNumber = rcNumber, model = model, city = city))
            wanted.renterId != null && wanted.renterId != renterId ->
                throw SQLiteConstraintException("Vehicle $vehicleNumber is rented to someone else")
            else -> {
                if (current != null && current.id != wanted.id) updateVehicle(current.copy(renterId = null))
                updateVehicle(
                    wanted.copy(
                        renterId = renterId,
                        rcNumber = rcNumber.ifEmpty { wanted.rcNumber },
                        model = model.ifEmpty { wanted.model },
                        city = city,
                    ),
                )
            }
        }
    }
}
