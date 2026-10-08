package com.josephlawyer.app.office.cases
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.AttachMoney
import androidx.compose.material.icons.filled.Balance
import androidx.compose.material.icons.filled.Folder
import androidx.compose.material.icons.filled.Gavel
import androidx.compose.material.icons.filled.Person
import androidx.compose.material.icons.filled.Place
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ExposedDropdownMenuBox
import androidx.compose.material3.ExposedDropdownMenuDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.MenuAnchorType
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import com.josephlawyer.app.R
import com.josephlawyer.app.core.util.formatNumClean
import com.josephlawyer.app.core.data.CaseEntity
import com.josephlawyer.app.core.data.Client
import com.josephlawyer.app.office.components.AutoCompleteField
import com.josephlawyer.app.office.components.ChipSelector
import com.josephlawyer.app.office.components.FieldLabel
import com.josephlawyer.app.office.components.FormSheet
import com.josephlawyer.app.office.components.LabeledField
import com.josephlawyer.app.office.viewmodel.AppViewModel
import kotlinx.coroutines.launch
import com.josephlawyer.app.office.components.InputFieldLabel
import com.josephlawyer.app.office.components.SyncedOutlinedTextField

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun CaseFormDialog(
    initial: CaseEntity?,
    clients: List<Client>,
    vm: AppViewModel,
    defaultClientId: Long = -1L,
    onDismiss: () -> Unit,
    onSave: (CaseEntity) -> Unit,
) {
    var courtSuggestions by remember { mutableStateOf(emptyList<String>()) }
    var opponentSuggestions by remember { mutableStateOf(emptyList<String>()) }
    var titleSuggestions by remember { mutableStateOf(emptyList<String>()) }
    var judgeSuggestions by remember { mutableStateOf(emptyList<String>()) }
    LaunchedEffect(Unit) {
        courtSuggestions = vm.courtSuggestions()
        opponentSuggestions = vm.opponentSuggestions()
        titleSuggestions = vm.caseTitleSuggestions()
        judgeSuggestions = vm.judgeSuggestions()
    }

    val initialNumberParts = initial?.caseNumber?.split("/") ?: listOf("", "")

    var caseNumber by remember { mutableStateOf(if (initial != null) initialNumberParts.getOrNull(0) ?: "" else vm.caseDraft.number.value) }
    var caseYear by remember { mutableStateOf(if (initial != null) initial?.caseYear?.ifEmpty { initialNumberParts.getOrNull(1) ?: "" } ?: "" else vm.caseDraft.year.value) }
    var title by remember { mutableStateOf(initial?.title ?: vm.caseDraft.title.value) }
    var court by remember { mutableStateOf(initial?.court ?: vm.caseDraft.court.value) }
    var judgeName by remember { mutableStateOf(initial?.judgeName ?: vm.caseDraft.judgeName.value) }
    var opponent by remember { mutableStateOf(initial?.opponent ?: vm.caseDraft.opponent.value) }
    var description by remember { mutableStateOf(initial?.description ?: vm.caseDraft.description.value) }
    var fees by remember { mutableStateOf(initial?.fees?.takeIf { it > 0 }?.let { formatNumClean(it) } ?: vm.caseDraft.fees.value) }
    var paid by remember { mutableStateOf(initial?.paid?.takeIf { it > 0 }?.let { formatNumClean(it) } ?: vm.caseDraft.paid.value) }
    var caseType by remember { mutableStateOf(initial?.caseType ?: vm.caseDraft.caseType.value) }
    var criminalType by remember { mutableStateOf(initial?.criminalType ?: vm.caseDraft.criminalType.value) }
    var capacity by remember { mutableStateOf(initial?.capacity ?: vm.caseDraft.capacity.value) }
    var status by remember { mutableStateOf(initial?.status ?: vm.caseDraft.status.value) }
    var clientId by remember { mutableStateOf(initial?.clientId ?: if (defaultClientId > 0) defaultClientId else vm.caseDraft.clientId.value) }
    var expanded by remember { mutableStateOf(false) }

    val scope = rememberCoroutineScope()
    // حالة تحذير التكرار
    var showDuplicateWarning by remember { mutableStateOf(false) }
    var pendingCase by remember { mutableStateOf<CaseEntity?>(null) }
    // حالة حوار تحديث ملف المكتب
    var showOfficeFileUpdateDialog by remember { mutableStateOf(false) }
    var pendingCaseForOfficeUpdate by remember { mutableStateOf<CaseEntity?>(null) }

    fun updateDrafts() {
        if (initial == null) {
            vm.caseDraft.number.value = caseNumber
            vm.caseDraft.year.value = caseYear
            vm.caseDraft.title.value = title
            vm.caseDraft.court.value = court
            vm.caseDraft.judgeName.value = judgeName
            vm.caseDraft.opponent.value = opponent
            vm.caseDraft.description.value = description
            vm.caseDraft.fees.value = fees
            vm.caseDraft.paid.value = paid
            vm.caseDraft.caseType.value = caseType
            vm.caseDraft.criminalType.value = criminalType
            vm.caseDraft.capacity.value = capacity
            vm.caseDraft.status.value = status
            vm.caseDraft.clientId.value = clientId
        }
    }

    val caseTypes = listOf("مدنية", "جنائية", "تجارية", "إدارية", "عمالية", "أحوال شخصية", "تنفيذية")

    val capacityOptions = when (caseType) {
        "جنائية" -> listOf("متهم", "مجني عليه")
        "تنفيذية" -> listOf("طالب التنفيذ", "المنفذ ضده")
        else -> listOf("مدعي", "مدعى عليه")
    }

    LaunchedEffect(caseType) {
        if (capacity !in capacityOptions) {
            capacity = capacityOptions.first()
            updateDrafts()
        }
    }

    FormSheet(
        title = if (initial == null) stringResource(R.string.case_form_add_title) else stringResource(R.string.case_form_edit_title),
        titleIcon = Icons.Default.Gavel,
        // رقم القضية اختياري — يمكن حفظ قضية جديدة بلا رقم (يُطلب فقط الموضوع والموكل)
        confirmEnabled = title.isNotBlank() && clientId > 0,
        onDismiss = {
            onDismiss()
        },
        onConfirm = {
            val caseEntity = (initial ?: CaseEntity(caseNumber = "", title = "", clientId = 0)).copy(
                caseNumber = caseNumber.trim(),
                caseYear = caseYear.trim(),
                title = title.trim(),
                clientId = clientId,
                court = court.trim(),
                judgeName = judgeName.trim(),
                caseType = caseType,
                criminalType = criminalType,
                opponent = opponent.trim(),
                capacity = capacity,
                status = status,
                fees = fees.toDoubleOrNull() ?: 0.0,
                paid = paid.toDoubleOrNull() ?: 0.0,
                description = description.trim(),
            )
            // فحص التكرار قبل الحفظ
            scope.launch {
                // لا يُفحص التكرار للقضايا بلا رقم (حتى لا تُعتبر كل القضايا غير المرقمة مكررة)
                val duplicate = if (caseEntity.caseNumber.isBlank()) null
                    else vm.findDuplicateCase(caseEntity.caseNumber, caseEntity.caseYear, caseEntity.id)
                if (duplicate != null) {
                    pendingCase = caseEntity
                    showDuplicateWarning = true
                } else {
                    // عند التعديل: التحقق من وجود ملفات مكتب مرتبطة
                    if (initial != null && caseEntity.id > 0 && vm.hasOfficeFilesForCase(caseEntity.id)) {
                        pendingCaseForOfficeUpdate = caseEntity
                        showOfficeFileUpdateDialog = true
                    } else {
                        onSave(caseEntity)
                        if (initial == null) vm.clearDraftCase()
                        onDismiss()
                    }
                }
            }
        },
    ) {
        Row(modifier = Modifier.fillMaxWidth()) {
            // حقول مبنية على TextFieldState تحافظ على موضع العرض والمؤشر عند النقر
            // (إصلاح مشكلة القفز إلى بداية النصوص الطويلة) — انظر SyncedOutlinedTextField.
            com.josephlawyer.app.office.components.SyncedOutlinedTextField(
                value = caseNumber,
                onValueChange = { caseNumber = it; updateDrafts() },
                label = { com.josephlawyer.app.office.components.InputFieldLabel(stringResource(R.string.case_form_case_number_label)) },
                modifier = Modifier.weight(1f).padding(end = 4.dp),
                singleLine = true,
                leadingIcon = {
                    Icon(Icons.Default.Balance, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
                },
            )
            com.josephlawyer.app.office.components.SyncedOutlinedTextField(
                value = caseYear,
                onValueChange = { caseYear = it; updateDrafts() },
                label = { com.josephlawyer.app.office.components.InputFieldLabel(stringResource(R.string.case_form_year_label)) },
                modifier = Modifier.weight(0.5f).padding(start = 4.dp),
                singleLine = true,
            )
        }

        AutoCompleteField(
            title,
            { title = it; updateDrafts() },
            stringResource(R.string.case_form_subject_label),
            titleSuggestions,
            leadingIcon = Icons.Default.Folder,
        )

        ExposedDropdownMenuBox(expanded = expanded, onExpandedChange = { expanded = it }) {
            OutlinedTextField(
                value = if (clientId > 0) clients.firstOrNull { it.id == clientId }?.name ?: stringResource(R.string.case_form_choose_client) else stringResource(R.string.case_form_choose_client),
                onValueChange = {},
                readOnly = true,
                label = { com.josephlawyer.app.office.components.InputFieldLabel(stringResource(R.string.case_form_client_label)) },
                leadingIcon = {
                    Icon(Icons.Default.Person, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
                },
                trailingIcon = { ExposedDropdownMenuDefaults.TrailingIcon(expanded = expanded) },
                modifier = Modifier.menuAnchor(MenuAnchorType.PrimaryNotEditable).fillMaxWidth(),
            )
            // ألوان القائمة من ثيم التطبيق (بلا أبيض قسري) لتتسق مع الوضع الداكن
            ExposedDropdownMenu(
                expanded = expanded,
                onDismissRequest = { expanded = false },
            ) {
                clients.forEach { c ->
                    DropdownMenuItem(
                        text = { Text(c.name, color = MaterialTheme.colorScheme.onSurface) },
                        onClick = { clientId = c.id; expanded = false; updateDrafts() },
                    )
                }
            }
        }

        FieldLabel(stringResource(R.string.case_form_type_label))
        ChipSelector(caseTypes, caseType) { caseType = it; updateDrafts() }

        if (caseType == "جنائية") {
            FieldLabel(stringResource(R.string.case_form_criminal_classification_label))
            ChipSelector(listOf("جسيمة", "غير جسيم"), criminalType) { criminalType = it; updateDrafts() }
        }

        FieldLabel(stringResource(R.string.case_form_capacity_label))
        ChipSelector(capacityOptions, capacity) { capacity = it; updateDrafts() }

        FieldLabel(stringResource(R.string.case_form_status_label))
        ChipSelector(listOf("منظورة", "مؤجلة", "محجوزة", "محكوم فيها", "تنفيذ", "قيد المعاملة"), status, labelOf = { com.josephlawyer.app.core.data.stableKeyLabel(it) }) { status = it; updateDrafts() }

        AutoCompleteField(
            court,
            { court = it; updateDrafts() },
            stringResource(R.string.case_form_court_label),
            courtSuggestions,
            leadingIcon = Icons.Default.Place,
        )
        AutoCompleteField(
            judgeName,
            { judgeName = it; updateDrafts() },
            stringResource(R.string.case_form_judge_label),
            judgeSuggestions,
            leadingIcon = Icons.Default.Gavel,
        )
        AutoCompleteField(
            opponent,
            { opponent = it; updateDrafts() },
            stringResource(R.string.case_form_opponent_label),
            opponentSuggestions,
            leadingIcon = Icons.Default.Person,
        )
        LabeledField(
            fees,
            { fees = it; updateDrafts() },
            stringResource(R.string.case_form_fees_label),
            KeyboardType.Number,
            leadingIcon = Icons.Default.AttachMoney,
        )
        LabeledField(paid, { paid = it; updateDrafts() }, stringResource(R.string.case_form_paid_label), KeyboardType.Number)
        LabeledField(description, { description = it; updateDrafts() }, stringResource(R.string.case_form_details_label), singleLine = false, minLines = 2)
    }

    // نافذة تحذير التكرار
    val duplicateCase = pendingCase
    if (showDuplicateWarning && duplicateCase != null) {
        val caseNum = if (duplicateCase.caseYear.isNotEmpty())
            "${duplicateCase.caseNumber}/ ${duplicateCase.caseYear}"
        else
            duplicateCase.caseNumber
        AlertDialog(
            onDismissRequest = {
                showDuplicateWarning = false
                pendingCase = null
            },
            title = { Text(stringResource(R.string.case_form_duplicate_title)) },
            text = { Text(stringResource(R.string.case_form_duplicate_message, caseNum)) },
            confirmButton = {
                TextButton(onClick = {
                    val caseEntity = duplicateCase
                    // عند التعديل: التحقق من وجود ملفات مكتب مرتبطة
                    scope.launch {
                        if (initial != null && caseEntity.id > 0 && vm.hasOfficeFilesForCase(caseEntity.id)) {
                            pendingCaseForOfficeUpdate = caseEntity
                            showOfficeFileUpdateDialog = true
                        } else {
                            onSave(caseEntity)
                            if (initial == null) vm.clearDraftCase()
                            onDismiss()
                        }
                    }
                    showDuplicateWarning = false
                    pendingCase = null
                }) { Text(stringResource(R.string.case_form_save_anyway)) }
            },
            dismissButton = {
                TextButton(onClick = {
                    showDuplicateWarning = false
                    pendingCase = null
                }) { Text(stringResource(R.string.common_cancel)) }
            },
        )
    }

    // حوار تحديث ملف المكتب عند تعديل بيانات القضية
    val caseToSave = pendingCaseForOfficeUpdate
    if (showOfficeFileUpdateDialog && caseToSave != null) {
        AlertDialog(
            onDismissRequest = {
                showOfficeFileUpdateDialog = false
                // حفظ القضية بدون تحديث ملف المكتب
                onSave(caseToSave)
                if (initial == null) vm.clearDraftCase()
                pendingCaseForOfficeUpdate = null
                onDismiss()
            },
            title = { Text(stringResource(R.string.office_file_update_dialog_title)) },
            text = { Text(stringResource(R.string.office_file_update_dialog_message)) },
            confirmButton = {
                TextButton(onClick = {
                    showOfficeFileUpdateDialog = false
                    val linkedClient = clients.firstOrNull { it.id == caseToSave.clientId }
                    vm.saveCaseAndUpdateOfficeFiles(caseToSave, linkedClient)
                    if (initial == null) vm.clearDraftCase()
                    pendingCaseForOfficeUpdate = null
                    onDismiss()
                }) { Text(stringResource(R.string.common_yes)) }
            },
            dismissButton = {
                TextButton(onClick = {
                    showOfficeFileUpdateDialog = false
                    onSave(caseToSave)
                    if (initial == null) vm.clearDraftCase()
                    pendingCaseForOfficeUpdate = null
                    onDismiss()
                }) { Text(stringResource(R.string.common_no)) }
            },
        )
    }
}