package com.zmr.rent.ui.payment

import android.database.sqlite.SQLiteException
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.zmr.rent.data.entity.PaymentLine
import com.zmr.rent.data.entity.PaymentMethod
import com.zmr.rent.data.entity.PaymentType
import com.zmr.rent.data.entity.RenterWithVehicle
import com.zmr.rent.data.repository.CorrectPaymentResult
import com.zmr.rent.data.repository.PaymentError
import com.zmr.rent.data.repository.PaymentRepository
import com.zmr.rent.data.repository.RecordPaymentResult
import com.zmr.rent.data.repository.RenterRepository
import com.zmr.rent.domain.Money
import com.zmr.rent.domain.PaymentSettings
import com.zmr.rent.domain.Upi
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

data class InitialPaymentForm(
    val method: PaymentMethod? = null,
    val reference: String = "",
    /** Rent payments only: the rupees being paid, as typed. */
    val amount: String? = null,
    val errors: Set<PaymentError> = emptySet(),
    val isSaving: Boolean = false,
    val saveFailed: Boolean = false,
    val saved: Boolean = false,
)

/** The Correct payment dialog, open while not null. */
data class CorrectionForm(
    val line: PaymentLine,
    /** The correct rupees, as typed. */
    val amount: String,
    val reason: String = "",
    val errors: Set<PaymentError> = emptySet(),
    val isSaving: Boolean = false,
    val saveFailed: Boolean = false,
)

data class InitialPaymentUiState(
    val isLoading: Boolean = true,
    val renter: RenterWithVehicle? = null,
    val settings: PaymentSettings = PaymentSettings(),
    /** Every payment for this renter, newest first, with its corrections. */
    val payments: List<PaymentLine> = emptyList(),
    val form: InitialPaymentForm = InitialPaymentForm(),
    val correction: CorrectionForm? = null,
    /** True for a weekly-rent payment; false for the first payment (deposit and advance). */
    val forRent: Boolean = false,
) {
    /** What the renter should pay now. */
    val amountPaise: Long
        get() = if (forRent) {
            form.amount?.let(Money::parseRupees) ?: renter?.renter?.weeklyRentPaise ?: 0
        } else {
            settings.initialTotalPaise
        }

    /** Deposit and advance already saved for this renter; empty until collected. */
    val recorded: List<PaymentLine>
        get() = payments.filter { it.payment.type == PaymentType.DEPOSIT || it.payment.type == PaymentType.ADVANCE }

    val notFound: Boolean get() = !isLoading && renter == null

    /** The "upi://pay" link for ZMR's QR code. */
    val upiLink: String?
        get() = if (settings.hasUpi) Upi.qrLink(settings.upiId, settings.payeeName) else null
}

/**
 * The step after adding a renter: collect the deposit and rent advance by UPI QR code, bank
 * transfer or cash, then record it with the transaction reference.
 */
class InitialPaymentViewModel(
    private val renterId: Long,
    private val forRent: Boolean,
    renterRepository: RenterRepository,
    private val paymentRepository: PaymentRepository,
) : ViewModel() {

    private val form = MutableStateFlow(InitialPaymentForm())
    private val correction = MutableStateFlow<CorrectionForm?>(null)

    val state: StateFlow<InitialPaymentUiState> = combine(
        flow { emit(renterRepository.getRenter(renterId)) },
        paymentRepository.observeSettings(),
        paymentRepository.observePayments(renterId),
        form,
        correction,
    ) { renter, settings, payments, form, correction ->
        InitialPaymentUiState(
            isLoading = false,
            renter = renter,
            settings = settings,
            payments = PaymentLine.of(payments).reversed(),
            form = form,
            correction = correction,
            forRent = forRent,
        )
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), InitialPaymentUiState(forRent = forRent))

    fun startCorrection(line: PaymentLine) {
        correction.value = CorrectionForm(line, amount = Money.toInputText(line.amountPaise))
    }

    fun cancelCorrection() {
        if (correction.value?.isSaving != true) correction.value = null
    }

    fun onCorrectionAmountChange(value: String) = correction.update {
        it?.copy(
            amount = value.filter { char -> char in '0'..'9' }.take(6),
            errors = it.errors - PaymentError.AMOUNT_INVALID - PaymentError.AMOUNT_UNCHANGED,
        )
    }

    fun onCorrectionReasonChange(value: String) = correction.update {
        it?.copy(reason = value.take(PaymentRepository.MAX_REASON_LENGTH), errors = it.errors - PaymentError.REASON_REQUIRED)
    }

    fun saveCorrection() {
        val current = correction.value ?: return
        if (current.isSaving) return
        correction.value = current.copy(isSaving = true, saveFailed = false)
        viewModelScope.launch {
            val result = try {
                paymentRepository.correctPayment(current.line.payment.id, Money.parseRupees(current.amount) ?: -1, current.reason)
            } catch (e: SQLiteException) {
                null
            }
            correction.value = when (result) {
                CorrectPaymentResult.Saved, CorrectPaymentResult.NotFound -> null
                is CorrectPaymentResult.Invalid -> current.copy(errors = result.errors)
                null -> current.copy(saveFailed = true)
            }
        }
    }

    fun onMethodChange(method: PaymentMethod) = form.update {
        // A UPI reference is not a cash receipt number, so start again when the method changes.
        it.copy(
            method = method,
            reference = if (method == it.method) it.reference else "",
            errors = it.errors - PaymentError.METHOD_REQUIRED - PaymentError.REFERENCE_REQUIRED,
        )
    }

    fun onReferenceChange(value: String) = form.update {
        it.copy(
            reference = value.take(PaymentRepository.MAX_REFERENCE_LENGTH),
            errors = it.errors - PaymentError.REFERENCE_REQUIRED,
        )
    }

    fun onAmountChange(value: String) = form.update { it.copy(amount = value.filter { char -> char in '0'..'9' }.take(6)) }

    fun save() {
        val current = form.value
        if (current.isSaving || current.saved) return
        val settings = state.value.settings
        form.update { it.copy(isSaving = true, saveFailed = false) }
        viewModelScope.launch {
            val result = try {
                if (forRent) {
                    paymentRepository.recordRent(renterId, current.method, current.reference, state.value.amountPaise)
                } else {
                    paymentRepository.recordInitialPayment(
                        renterId = renterId,
                        method = current.method,
                        reference = current.reference,
                        depositPaise = settings.depositPaise,
                        advancePaise = settings.advancePaise,
                    )
                }
            } catch (e: SQLiteException) {
                null
            }
            form.update {
                when (result) {
                    RecordPaymentResult.Saved -> it.copy(isSaving = false, saved = true)
                    is RecordPaymentResult.Invalid -> it.copy(isSaving = false, errors = result.errors)
                    // Already saved or renter gone: the screen shows that from the data itself.
                    RecordPaymentResult.AlreadyRecorded, RecordPaymentResult.RenterNotFound ->
                        it.copy(isSaving = false)
                    null -> it.copy(isSaving = false, saveFailed = true)
                }
            }
        }
    }
}
