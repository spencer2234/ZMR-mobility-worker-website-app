package com.zmr.rent.data.entity

import androidx.room.Entity
import androidx.room.ForeignKey
import androidx.room.Index
import androidx.room.PrimaryKey
import java.time.LocalDate

/**
 * A finished rental: which vehicle a renter had, and from when to when. Written when a renter
 * is saved as on hold with the reason Returned; the vehicle then goes back to the inventory and
 * can be rented to someone else. Never changed or deleted.
 */
@Entity(
    tableName = "rental_history",
    indices = [Index(value = ["renterId"]), Index(value = ["vehicleId"])],
    foreignKeys = [
        ForeignKey(entity = Renter::class, parentColumns = ["id"], childColumns = ["renterId"]),
        ForeignKey(entity = Vehicle::class, parentColumns = ["id"], childColumns = ["vehicleId"]),
    ],
)
data class RentalHistory(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val renterId: Long,
    val vehicleId: Long,
    /** The vehicle number at the time, kept even if the vehicle's number is corrected later. */
    val vehicleNumber: String,
    val fromDate: LocalDate,
    /** The day the vehicle came back. */
    val toDate: LocalDate,
    /** Name of the app user who recorded the return. */
    val recordedBy: String,
    val recordedAt: Long,
)

/** A vehicle coming back: on which day, and who recorded it when. */
data class VehicleReturn(val on: LocalDate, val recordedBy: String, val recordedAt: Long)
