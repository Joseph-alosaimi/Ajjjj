package com.josephlawyer.app.office.dashboard
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import com.josephlawyer.app.R
import com.josephlawyer.app.core.data.CaseEntity
import com.josephlawyer.app.core.data.Execution
import com.josephlawyer.app.core.data.Judgment
import com.josephlawyer.app.core.data.Session
import com.josephlawyer.app.office.components.AutoCompleteField
import com.josephlawyer.app.office.components.ChipSelector
import com.josephlawyer.app.office.components.DatePickerField
import com.josephlawyer.app.office.components.FieldLabel
import com.josephlawyer.app.office.components.FormSheet
import com.josephlawyer.app.office.components.LabeledField
import com.josephlawyer.app.core.util.formatNumClean
import com.josephlawyer.app.office.viewmodel.AppViewModel

@Composable
fun SessionFormDialog(case: CaseEntity?, initial: Session?, vm: AppViewModel, onDismiss: () -> Unit, onSave: (Session) -> Unit) {
    val caseId = case?.id ?: 0L
    val defaultCourt = case?.court ?: ""
    val defaultJudge = case?.judgeName ?: ""

    val date = if (initial != null) {
        rememberSaveable { mutableLongStateOf(initial.date) }
    } else {
        vm.sessionDraft.date
    }

    val nextDate = if (initial != null) {
        rememberSaveable { mutableLongStateOf(initial.nextDate) }
    } else {
        vm.sessionDraft.nextDate
    }

    val court = if (initial != null) {
        rememberSaveable { mutableStateOf(initial.court) }
    } else {
        vm.sessionDraft.court
    }
    if (court.value.isBlank() && defaultCourt.isNotBlank()) {
        court.value = defaultCourt
    }

    val judgeName = if (initial != null) {
        rememberSaveable { mutableStateOf(initial.judgeName) }
    } else {
        vm.sessionDraft.judgeName
    }
    if (judgeName.value.isBlank() && defaultJudge.isNotBlank()) {
        judgeName.value = defaultJudge
    }

    val purpose = if (initial != null) {
        rememberSaveable { mutableStateOf(initial.purpose) }
    } else {
        vm.sessionDraft.purpose
    }

    val decision = if (initial != null) {
        rememberSaveable { mutableStateOf(initial.decision) }
    } else {
        vm.sessionDraft.decision
    }

    val done = if (initial != null) {
        rememberSaveable { mutableStateOf(initial.done) }
    } else {
        vm.sessionDraft.done
    }

    val notes = if (initial != null) {
        rememberSaveable { mutableStateOf(initial.notes) }
    } else {
        vm.sessionDraft.notes
    }

    var purposeSuggestions by remember { mutableStateOf(emptyList<String>()) }
    var decisionSuggestions by remember { mutableStateOf(emptyList<String>()) }
    var previousNextDate by remember { mutableLongStateOf(0L) }
    LaunchedEffect(caseId, initial?.id) {
        purposeSuggestions = vm.purposeSuggestions()
        decisionSuggestions = vm.decisionSuggestions()
        val previous = vm.sessionsFor(caseId)
            .filter { it.id != (initial?.id ?: 0L) && it.date > 0L }
            .maxByOrNull { it.date }
        previousNextDate = previous?.nextDate?.takeIf { it > 0L } ?: 0L
    }

    FormSheet(
        title = if (initial == null) stringResource(R.string.subform_session_add_title) else stringResource(R.string.subform_session_edit_title),
        onDismiss = {
            onDismiss()
        },
        onConfirm = {
            onSave(
                (initial ?: Session(caseId = caseId, date = 0)).copy(
                    caseId = caseId, date = date.value, nextDate = nextDate.value,
                    court = court.value.trim(), judgeName = judgeName.value.trim(),
                    purpose = purpose.value.trim(), decision = decision.value.trim(),
                    done = done.value, notes = notes.value.trim(),
                ),
            )
            if (initial == null) vm.clearDraftSession()
            onDismiss()
        },
    ) {
        DatePickerField(stringResource(R.string.subform_session_date), date.value) { date.value = it }
        TextButton(
            onClick = { if (previousNextDate > 0L) date.value = previousNextDate },
            enabled = previousNextDate > 0L,
            modifier = Modifier.fillMaxWidth(),
        ) {
            Text(stringResource(R.string.subform_use_previous_next_date))
        }
        AutoCompleteField(purpose.value, { purpose.value = it }, stringResource(R.string.subform_session_purpose), purposeSuggestions)
        AutoCompleteField(court.value, { court.value = it }, stringResource(R.string.subform_court), listOf())
        AutoCompleteField(judgeName.value, { judgeName.value = it }, stringResource(R.string.subform_judge), listOf())
        Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.fillMaxWidth().padding(vertical = 8.dp)) {
            Text(stringResource(R.string.subform_session_done), modifier = Modifier.weight(1f))
            Switch(checked = done.value, onCheckedChange = { done.value = it })
        }
        DatePickerField(stringResource(R.string.subform_next_session), nextDate.value) { nextDate.value = it }
        Row(
            modifier = Modifier.fillMaxWidth().padding(top = 4.dp, bottom = 8.dp),
            horizontalArrangement = Arrangement.spacedBy(4.dp),
        ) {
            listOf(7 to R.string.subform_next_week, 14 to R.string.subform_next_two_weeks, 21 to R.string.subform_next_three_weeks, 28 to R.string.subform_next_four_weeks).forEach { (days, label) ->
                FilledTonalButton(
                    onClick = {
                        val base = if (date.value > 0L) date.value else System.currentTimeMillis()
                        nextDate.value = base + days * 86_400_000L
                    },
                    modifier = Modifier.weight(1f),
                    contentPadding = androidx.compose.foundation.layout.PaddingValues(horizontal = 4.dp, vertical = 6.dp),
                ) {
                    Text(stringResource(label), style = MaterialTheme.typography.labelSmall, maxLines = 1)
                }
            }
        }
        AutoCompleteField(decision.value, { decision.value = it }, stringResource(R.string.subform_decision), decisionSuggestions)
        LabeledField(notes.value, { notes.value = it }, stringResource(R.string.subform_notes), singleLine = false)
    }
}

@Composable
fun JudgmentFormDialog(case: CaseEntity?, initial: Judgment?, vm: AppViewModel, onDismiss: () -> Unit, onSave: (Judgment) -> Unit) {
    val caseId = case?.id ?: 0L
    val defaultCourt = case?.court ?: ""
    val defaultJudge = case?.judgeName ?: ""

    val initialNumberParts = initial?.judgmentNumber?.split("/") ?: listOf("", "")

    val judgmentNumber = if (initial != null) {
        rememberSaveable { mutableStateOf(initialNumberParts.getOrNull(0) ?: "") }
    } else {
        vm.judgmentDraft.number
    }

    val judgmentYear = if (initial != null) {
        rememberSaveable { mutableStateOf(initial.judgmentYear.ifEmpty { initialNumberParts.getOrNull(1) ?: "" }) }
    } else {
        vm.judgmentDraft.year
    }

    val date = if (initial != null) {
        rememberSaveable { mutableLongStateOf(initial.date) }
    } else {
        vm.judgmentDraft.date
    }

    val court = if (initial != null) {
        rememberSaveable { mutableStateOf(initial.court) }
    } else {
        vm.judgmentDraft.court
    }
    if (court.value.isBlank() && defaultCourt.isNotBlank()) court.value = defaultCourt

    val judgeName = if (initial != null) {
        rememberSaveable { mutableStateOf(initial.judgeName) }
    } else {
        vm.judgmentDraft.judgeName
    }
    if (judgeName.value.isBlank() && defaultJudge.isNotBlank()) judgeName.value = defaultJudge

    val summary = if (initial != null) {
        rememberSaveable { mutableStateOf(initial.summary) }
    } else {
        vm.judgmentDraft.summary
    }

    val inFavor = if (initial != null) {
        rememberSaveable { mutableStateOf(initial.inFavor) }
    } else {
        vm.judgmentDraft.inFavor
    }

    val appealable = if (initial != null) {
        rememberSaveable { mutableStateOf(initial.appealable) }
    } else {
        vm.judgmentDraft.appealable
    }

    val appealDeadline = if (initial != null) {
        rememberSaveable { mutableLongStateOf(initial.appealDeadline) }
    } else {
        vm.judgmentDraft.appealDeadline
    }

    val notes = if (initial != null) {
        rememberSaveable { mutableStateOf(initial.notes) }
    } else {
        vm.judgmentDraft.notes
    }

    FormSheet(
        title = if (initial == null) stringResource(R.string.subform_judgment_add_title) else stringResource(R.string.subform_judgment_edit_title),
        onDismiss = {
            onDismiss()
        },
        onConfirm = {
            onSave(
                (initial ?: Judgment(caseId = caseId, date = 0)).copy(
                    caseId = caseId,
                    judgmentNumber = judgmentNumber.value.trim(),
                    judgmentYear = judgmentYear.value.trim(),
                    date = date.value,
                    court = court.value.trim(),
                    judgeName = judgeName.value.trim(),
                    summary = summary.value.trim(),
                    inFavor = inFavor.value,
                    appealable = appealable.value,
                    appealDeadline = appealDeadline.value,
                    notes = notes.value.trim(),
                ),
            )
            if (initial == null) vm.clearDraftJudgment()
            onDismiss()
        },
    ) {
        Row(modifier = Modifier.fillMaxWidth()) {
            com.josephlawyer.app.office.components.Fields.LabeledField(
                judgmentNumber.value,
                { judgmentNumber.value = it },
                stringResource(R.string.subform_judgment_number),
                modifier = Modifier.weight(1f).padding(end = 4.dp)
            )
            com.josephlawyer.app.office.components.Fields.LabeledField(
                judgmentYear.value,
                { judgmentYear.value = it },
                stringResource(R.string.subform_year),
                modifier = Modifier.weight(0.5f).padding(start = 4.dp),
                keyboardType = KeyboardType.Number
            )
        }
        DatePickerField(stringResource(R.string.subform_judgment_date), date.value) { date.value = it }
        LabeledField(court.value, { court.value = it }, stringResource(R.string.subform_court))
        LabeledField(judgeName.value, { judgeName.value = it }, stringResource(R.string.subform_judge))
        LabeledField(summary.value, { summary.value = it }, stringResource(R.string.subform_judgment_text), singleLine = false, minLines = 2)
        Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.fillMaxWidth().padding(vertical = 8.dp)) {
            Text(stringResource(R.string.subform_judgment_in_favor), modifier = Modifier.weight(1f))
            Switch(checked = inFavor.value, onCheckedChange = { inFavor.value = it })
        }
        Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.fillMaxWidth().padding(vertical = 8.dp)) {
            Text(stringResource(R.string.subform_appealable), modifier = Modifier.weight(1f))
            Switch(checked = appealable.value, onCheckedChange = { appealable.value = it })
        }
        if (appealable.value) {
            DatePickerField(stringResource(R.string.subform_appeal_deadline), appealDeadline.value) { appealDeadline.value = it }
        }
        LabeledField(notes.value, { notes.value = it }, stringResource(R.string.subform_notes), singleLine = false)
    }
}

@Composable
fun ExecutionFormDialog(caseId: Long, initial: Execution?, vm: AppViewModel, onDismiss: () -> Unit, onSave: (Execution) -> Unit) {
    val initialNumberParts = initial?.fileNumber?.split("/") ?: listOf("", "")

    val fileNumber = if (initial != null) {
        rememberSaveable { mutableStateOf(initialNumberParts.getOrNull(0) ?: "") }
    } else {
        vm.executionDraft.fileNumber
    }

    val fileYear = if (initial != null) {
        rememberSaveable { mutableStateOf(initial.fileYear.ifEmpty { initialNumberParts.getOrNull(1) ?: "" }) }
    } else {
        vm.executionDraft.fileYear
    }

    val date = if (initial != null) {
        rememberSaveable { mutableLongStateOf(initial.date) }
    } else {
        vm.executionDraft.date
    }

    val amount = if (initial != null) {
        rememberSaveable { mutableStateOf(initial.amount.takeIf { it > 0 }?.let { formatNumClean(it) } ?: "") }
    } else {
        vm.executionDraft.amount
    }

    val collected = if (initial != null) {
        rememberSaveable { mutableStateOf(initial.collected.takeIf { it > 0 }?.let { formatNumClean(it) } ?: "") }
    } else {
        vm.executionDraft.collected
    }

    val status = if (initial != null) {
        rememberSaveable { mutableStateOf(initial.status) }
    } else {
        vm.executionDraft.status
    }

    val notes = if (initial != null) {
        rememberSaveable { mutableStateOf(initial.notes) }
    } else {
        vm.executionDraft.notes
    }

    FormSheet(
        title = if (initial == null) stringResource(R.string.subform_execution_add_title) else stringResource(R.string.subform_execution_edit_title),
        onDismiss = {
            onDismiss()
        },
        onConfirm = {
            onSave(
                (initial ?: Execution(caseId = caseId, date = 0)).copy(
                    caseId = caseId, date = date.value,
                    fileNumber = fileNumber.value.trim(),
                    fileYear = fileYear.value.trim(),
                    amount = amount.value.toDoubleOrNull() ?: 0.0,
                    collected = collected.value.toDoubleOrNull() ?: 0.0,
                    status = status.value, notes = notes.value.trim(),
                ),
            )
            if (initial == null) vm.clearDraftExecution()
            onDismiss()
        },
    ) {
        Row(modifier = Modifier.fillMaxWidth()) {
            com.josephlawyer.app.office.components.Fields.LabeledField(
                fileNumber.value,
                { fileNumber.value = it },
                stringResource(R.string.subform_execution_number),
                modifier = Modifier.weight(1f).padding(end = 4.dp)
            )
            com.josephlawyer.app.office.components.Fields.LabeledField(
                fileYear.value,
                { fileYear.value = it },
                stringResource(R.string.subform_year),
                modifier = Modifier.weight(0.5f).padding(start = 4.dp),
                keyboardType = KeyboardType.Number
            )
        }
        DatePickerField(stringResource(R.string.subform_execution_date), date.value) { date.value = it }
        LabeledField(amount.value, { amount.value = it }, stringResource(R.string.subform_required_amount), KeyboardType.Number)
        LabeledField(collected.value, { collected.value = it }, stringResource(R.string.subform_collected), KeyboardType.Number)
        FieldLabel(stringResource(R.string.subform_status))
        ChipSelector(listOf("قيد التنفيذ", "منفذ جزئيا", "منفذ بالكامل", "متوقف"), status.value) { status.value = it }
        LabeledField(notes.value, { notes.value = it }, stringResource(R.string.subform_notes), singleLine = false)
    }
}