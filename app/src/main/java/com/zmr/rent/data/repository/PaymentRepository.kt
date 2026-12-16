package com.zmr.rent.data.repository

import com.zmr.rent.data.dao.PaymentDao
import com.zmr.rent.data.dao.RenterDao
import com.zmr.rent.data.dao.SettingsDao
import com.zmr.rent.data.entity.Payment
import com.zmr.rent.data.entity.PaymentMethod
import com.zmr.rent.data.entity.PaymentType
import com.zmr.rent.data.session.Session
import com.zmr.rent.domain.Money
import com.zmr.rent.domain.PaymentSettings
import com.zmr.rent.domain.PaymentSettingsError
import com.zmr.rent.domain.PaymentSettingsValidator
import com.zmr.rent.domain.collapseSpaces
import java.time.Clock
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map

enum class PaymentError {
    METHOD_REQUIRED,
    REFERENCE_REQUIRED,
    AMOUNT_INVALID,

    /** Corrections only: why the payment is being corrected. */
    REASON_REQUIRED,

    /** Corrections only: the correct amount is what the payment already says. */
    AMOUNT_UNCHANGED,
}

sealed interface CorrectPaymentResult {
    data object Saved : CorrectPaymentResult
    data class Invalid(val errors: Set<PaymentError>) : CorrectPaymentResult

    /** No such payment, or it is itself a correction (correct the original instead). */
    data object NotFound : CorrectPaymentResult
}

sealed interface RecordPaymentResult {
    data object Saved : RecordPaymentResult
    data class Invalid(val errors: Set<PaymentError>) : RecordPaymentResult

    /** The deposit and advance for this renter were saved before; nothing new was added. */
    data object AlreadyRecorded : RecordPaymentResult
    data object RenterNotFound : RecordPaymentResult
}

sealed interface SaveSettingsResult {
    data object Saved : SaveSettingsResult
    data class Invalid(val errors: Set<PaymentSettingsError>) : SaveSettingsResult
}

/** Recording money received, and the founder's payment details. */
class PaymentRepository(
    private val paymentDao: PaymentDao,
    private val renterDao: RenterDao,
    private val settingsDao: SettingsDao,
    private val session: Session,
    private val clock: Clock,
) {
    fun observeSettings(): Flow<PaymentSettings> = settingsDao.observeAll().map(PaymentSettings::from)

    suspend fun saveSettings(settings: PaymentSettings): SaveSettingsResult {
        val clean = PaymentSettingsValidator.clean(settings)
        val errors = PaymentSettingsValidator.validate(clean)
        if (errors.isNotEmpty()) return SaveSettingsResult.Invalid(errors)
        settingsDao.upsertAll(clean.toSettings())
        return SaveSettingsResult.Saved
    }

    /** Renter id to the total paid toward rent. */
    fun observeRentCredits(): Flow<Map<Long, Long>> =
        paymentDao.observeRentCredits().map { credits -> credits.associate { it.renterId to it.paise } }

    fun observePayments(renterId: Long): Flow<List<Payment>> = paymentDao.observeForRenter(renterId)

    /**
     * Records the money a new renter pays up front: the deposit and the rent advance, as two
     * separate payment rows (never added together into one), both with the same method and
     * reference.
     */
    suspend fun recordInitialPayment(
        renterId: Long,
        method: PaymentMethod?,
        reference: String,
        depositPaise: Long,
        advancePaise: Long,
    ): RecordPaymentResult {
        val amountsValid = depositPaise in 0..Money.MAX_AMOUNT_PAISE && advancePaise in 0..Money.MAX_AMOUNT_PAISE &&
            depositPaise + advancePaise > 0
        return record(renterId, method, reference, amountsValid) { payment ->
            val payments = listOfNotNull(
                payment(PaymentType.DEPOSIT, depositPaise).takeIf { depositPaise > 0 },
                payment(PaymentType.ADVANCE, advancePaise).takeIf { advancePaise > 0 },
            )
            val saved = paymentDao.insertInitialPaymentsOnce(renterId, payments)
            if (saved) RecordPaymentResult.Saved else RecordPaymentResult.AlreadyRecorded
        }
    }

    /** Records one weekly-rent payment. */
    suspend fun recordRent(renterId: Long, method: PaymentMethod?, reference: String, amountPaise: Long) =
        record(renterId, method, reference, amountsValid = amountPaise in 1..Money.MAX_AMOUNT_PAISE) { payment ->
            paymentDao.insertAll(listOf(payment(PaymentType.RENT, amountPaise)))
            RecordPaymentResult.Saved
        }

    /**
     * Fixes a payment typed wrong. Payments are never changed, so this adds a correction row
     * for the difference between what the payment adds up to now and [correctPaise] (0 cancels
     * it). The correction keeps the original's type, method and reference, so totals, past due
     * and reports all come out right, and both rows stay in the history with who and why.
     */
    suspend fun correctPayment(paymentId: Long, correctPaise: Long, reason: String): CorrectPaymentResult {
        val cleanReason = reason.collapseSpaces().take(MAX_REASON_LENGTH)
        val rows = paymentDao.getWithCorrections(paymentId)
        val original = rows.firstOrNull { it.id == paymentId && it.correctsPaymentId == null }
            ?: return CorrectPaymentResult.NotFound
        val differencePaise = correctPaise - rows.sumOf { it.amountPaise }
        val errors = buildSet {
            if (correctPaise !in 0..Money.MAX_AMOUNT_PAISE) add(PaymentError.AMOUNT_INVALID)
            else if (differencePaise == 0L) add(PaymentError.AMOUNT_UNCHANGED)
            if (cleanReason.isEmpty()) add(PaymentError.REASON_REQUIRED)
        }
        if (errors.isNotEmpty()) return CorrectPaymentResult.Invalid(errors)
        val now = clock.millis()
        paymentDao.insertAll(
            listOf(
                original.copy(
                    id = 0,
                    amountPaise = differencePaise,
                    receivedAt = now,
                    enteredBy = session.userName,
                    enteredAt = now,
                    correctsPaymentId = original.id,
                    correctionReason = cleanReason,
                ),
            ),
        )
        return CorrectPaymentResult.Saved
    }

    /**
     * What every payment needs: a method, a reference and a valid amount. When they are there,
     * [save] gets a function that makes this renter's payment rows, stamped with who and when.
     */
    private suspend fun record(
        renterId: Long,
        method: PaymentMethod?,
        reference: String,
        amountsValid: Boolean,
        save: suspend (payment: (PaymentType, Long) -> Payment) -> RecordPaymentResult,
    ): RecordPaymentResult {
        val cleanReference = reference.collapseSpaces().uppercase().take(MAX_REFERENCE_LENGTH)
        val errors = buildSet {
            if (method == null) add(PaymentError.METHOD_REQUIRED)
            if (cleanReference.isEmpty()) add(PaymentError.REFERENCE_REQUIRED)
            if (!amountsValid) add(PaymentError.AMOUNT_INVALID)
        }
        if (errors.isNotEmpty() || method == null) return RecordPaymentResult.Invalid(errors)
        val renter = renterDao.findById(renterId) ?: return RecordPaymentResult.RenterNotFound
        val now = clock.millis()
        return save { type, amountPaise ->
            Payment(
                renterId = renterId,
                vehicleId = renter.vehicle.id,
                type = type,
                amountPaise = amountPaise,
                method = method,
                reference = cleanReference,
                receivedAt = now,
                enteredBy = session.userName,
                enteredAt = now,
            )
        }
    }

    companion object {
        const val MAX_REFERENCE_LENGTH = 40
        const val MAX_REASON_LENGTH = 120
    }
}
