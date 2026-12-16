package com.zmr.rent.ui.payment

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import com.zmr.rent.R
import com.zmr.rent.data.entity.PaymentLine
import com.zmr.rent.data.repository.PaymentError
import com.zmr.rent.domain.IndiaTime
import com.zmr.rent.domain.Money
import com.zmr.rent.ui.components.FormTextField
import com.zmr.rent.ui.labelRes
import java.time.Instant
import java.time.format.DateTimeFormatter

/**
 * A renter's payments, each with what it adds up to after corrections and a Correct button.
 * Corrections are listed under the payment they fix, with who made them and why.
 */
@Composable
fun PaymentHistory(lines: List<PaymentLine>, onCorrect: (PaymentLine) -> Unit) {
    val locale = LocalConfiguration.current.locales[0]
    val formatter = remember(locale) { DateTimeFormatter.ofPattern("d MMM yyyy, HH:mm", locale) }
    fun time(millis: Long) = Instant.ofEpochMilli(millis).atZone(IndiaTime.ZONE).format(formatter)

    lines.forEach { line ->
        val payment = line.payment
        Surface(
            shape = RoundedCornerShape(16.dp),
            border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
            modifier = Modifier.fillMaxWidth(),
        ) {
            Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                Text(
                    text = stringResource(
                        R.string.payment_recorded_line,
                        stringResource(payment.type.labelRes()),
                        Money.format(line.amountPaise),
                        stringResource(payment.method.labelRes()),
                    ),
                    style = MaterialTheme.typography.titleMedium,
                )
                Text(
                    text = stringResource(R.string.payment_recorded_detail, payment.reference, payment.enteredBy, time(payment.receivedAt)),
                    style = MaterialTheme.typography.bodyLarge,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                var runningPaise = payment.amountPaise
                if (line.isCorrected) {
                    Text(
                        text = stringResource(R.string.payment_first_recorded, Money.format(payment.amountPaise)),
                        style = MaterialTheme.typography.bodyLarge,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
                line.corrections.forEach { correction ->
                    runningPaise += correction.amountPaise
                    Text(
                        text = stringResource(
                            R.string.payment_corrected_line,
                            Money.format(runningPaise),
                            correction.enteredBy,
                            time(correction.enteredAt),
                            correction.correctionReason.orEmpty(),
                        ),
                        style = MaterialTheme.typography.bodyLarge,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
                TextButton(onClick = { onCorrect(line) }, modifier = Modifier.align(Alignment.End)) {
                    Text(stringResource(R.string.action_correct_payment))
                }
            }
        }
    }
}

/** Asks for the right amount and the reason, for [CorrectionForm.line]. */
@Composable
fun CorrectionDialog(
    form: CorrectionForm,
    onAmountChange: (String) -> Unit,
    onReasonChange: (String) -> Unit,
    onSave: () -> Unit,
    onCancel: () -> Unit,
) {
    AlertDialog(
        onDismissRequest = onCancel,
        title = { Text(stringResource(R.string.correct_payment_title)) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                Text(
                    stringResource(R.string.correct_payment_body, Money.format(form.line.amountPaise)),
                    style = MaterialTheme.typography.bodyLarge,
                )
                FormTextField(
                    value = form.amount,
                    onValueChange = onAmountChange,
                    labelRes = R.string.field_correct_amount,
                    errorRes = when {
                        PaymentError.AMOUNT_UNCHANGED in form.errors -> R.string.error_amount_unchanged
                        PaymentError.AMOUNT_INVALID in form.errors -> R.string.error_amount_invalid
                        else -> null
                    },
                    prefix = "₹ ",
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                )
                FormTextField(
                    value = form.reason,
                    onValueChange = onReasonChange,
                    labelRes = R.string.field_correction_reason,
                    errorRes = R.string.error_reason_required.takeIf { PaymentError.REASON_REQUIRED in form.errors },
                    keyboardOptions = KeyboardOptions(capitalization = KeyboardCapitalization.Sentences),
                )
                if (form.saveFailed) {
                    Text(
                        stringResource(R.string.error_save_failed),
                        style = MaterialTheme.typography.bodyLarge,
                        color = MaterialTheme.colorScheme.error,
                    )
                }
            }
        },
        confirmButton = {
            TextButton(onClick = onSave, enabled = !form.isSaving) { Text(stringResource(R.string.action_save_correction)) }
        },
        dismissButton = {
            TextButton(onClick = onCancel, enabled = !form.isSaving) { Text(stringResource(R.string.action_cancel)) }
        },
    )
}
