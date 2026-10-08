package com.josephlawyer.app.office.files
import android.app.Activity
import android.content.Intent
import android.provider.ContactsContract
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.ContactPhone
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ExposedDropdownMenuBox
import androidx.compose.material3.ExposedDropdownMenuDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.IconButtonDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.MenuAnchorType
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.josephlawyer.app.R
import com.josephlawyer.app.core.data.CaseEntity
import com.josephlawyer.app.core.data.Client
import com.josephlawyer.app.core.data.OfficeFile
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
fun OfficeFileFormDialog(
    initial: OfficeFile?,
    cases: List<CaseEntity>,
    clients: List<Client>,
    vm: AppViewModel,
    onDismiss: () -> Unit,
    onSave: (OfficeFile) -> Unit,
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val draft = vm.officeFileDraft

    var courtSuggestions by remember { mutableStateOf(emptyList<String>()) }
    var opponentSuggestions by remember { mutableStateOf(emptyList<String>()) }
    var titleSuggestions by remember { mutableStateOf(emptyList<String>()) }
    LaunchedEffect(Unit) {
        courtSuggestions = vm.courtSuggestions()
        opponentSuggestions = vm.opponentSuggestions()
        titleSuggestions = vm.caseTitleSuggestions()
    }

    var fileNumber by remember {
        mutableStateOf(initial?.fileNumber ?: draft.fileNumber.value)
    }
    var caseId by remember {
        mutableLongStateOf(initial?.caseId ?: draft.caseId.longValue.takeIf { it > 0 } ?: 0L)
    }
    var caseNumber by remember {
        mutableStateOf(initial?.caseNumber ?: draft.caseNumber.value)
    }
    var caseYear by remember {
        mutableStateOf(initial?.caseYear ?: draft.caseYear.value)
    }
    var title by remember {
        mutableStateOf(initial?.title ?: draft.title.value)
    }
    var caseType by remember {
        mutableStateOf(initial?.caseType ?: draft.caseType.value)
    }
    var court by remember {
        mutableStateOf(initial?.court ?: draft.court.value)
    }
    var clientId by remember {
        mutableLongStateOf(initial?.clientId ?: draft.clientId.longValue.takeIf { it > 0 } ?: 0L)
    }
    var clientName by remember {
        mutableStateOf(initial?.clientName ?: draft.clientName.value)
    }
    var clientPhone by remember {
        mutableStateOf(initial?.clientPhone ?: draft.clientPhone.value)
    }
    var capacity by remember {
        mutableStateOf(initial?.capacity ?: draft.capacity.value)
    }
    var opponent by remember {
        mutableStateOf(initial?.opponent ?: draft.opponent.value)
    }
    var details by remember {
        mutableStateOf(initial?.details ?: draft.details.value)
    }
    var color by remember {
        mutableStateOf(initial?.color ?: draft.color.value.ifBlank { "general" })
    }

    var caseMenuExpanded by remember { mutableStateOf(false) }
    var colorMenuExpanded by remember { mutableStateOf(false) }
    var clientMenuExpanded by remember { mutableStateOf(false) }
    var showNumberDuplicateWarning by remember { mutableStateOf(false) }
    var showContentDuplicateWarning by remember { mutableStateOf(false) }
    var pendingFile by remember { mutableStateOf<OfficeFile?>(null) }

    // === إصلاح البحث الخطي O(n) المتكرر داخل قائمة اختيار القضية المنسدلة ===
    // بدون هذه الخريطة، كانت caseOptionLabel تبحث خطيًا في كامل قائمة clients
    // لكل قضية معروضة في القائمة المنسدلة (cases.forEach أدناه)، فيتحوّل الأمر
    // إلى O(n×m) — انظر تقرير الأداء للتفاصيل.
    val clientById = remember(clients) { clients.associateBy { it.id } }

    fun caseOptionLabel(c: CaseEntity): String = buildString {
        append(c.title.ifBlank { "—" })
        if (c.caseNumber.isNotBlank()) {
            append(" (")
            append(c.caseNumber)
            if (c.caseYear.isNotBlank()) append("/${c.caseYear}")
            append(")")
        }
        val linkedClientName = when {
            c.clientId != null && c.clientId > 0 -> clientById[c.clientId]?.name.orEmpty()
            else -> ""
        }
        if (linkedClientName.isNotBlank()) {
            append(" — ")
            append(linkedClientName)
        }
    }

    // توليد رقم ملف تلقائي للجديد
    LaunchedEffect(initial?.id) {
        if (initial == null && fileNumber.isBlank()) {
            val generated = vm.generateNextOfficeFileNumber()
            fileNumber = generated
            draft.fileNumber.value = generated
        }
    }

    fun updateDrafts() {
        if (initial != null) return
        draft.fileNumber.value = fileNumber
        draft.caseId.longValue = caseId
        draft.caseNumber.value = caseNumber
        draft.caseYear.value = caseYear
        draft.title.value = title
        draft.caseType.value = caseType
        draft.court.value = court
        draft.clientId.longValue = clientId
        draft.clientName.value = clientName
        draft.clientPhone.value = clientPhone
        draft.capacity.value = capacity
        draft.opponent.value = opponent
        draft.details.value = details
        draft.color.value = color
    }

    fun applyCase(case: CaseEntity?) {
        if (case == null) {
            caseId = 0L
            updateDrafts()
            return
        }
        caseId = case.id
        caseNumber = case.caseNumber
        caseYear = case.caseYear
        // عند الربط بقضية: استبدال حقول النص دائمًا ببيانات القضية المختارة
        title = case.title
        caseType = case.caseType.ifBlank { "مدنية" }
        court = case.court
        opponent = case.opponent
        capacity = case.capacity.ifBlank {
            when (caseType) {
                "جنائية" -> "متهم"
                "تنفيذية" -> "طالب التنفيذ"
                else -> "مدعي"
            }
        }
        details = case.description
        if (case.clientId != null && case.clientId > 0) {
            clientId = case.clientId
            val client = clientById[case.clientId]
            if (client != null) {
                clientName = client.name
                clientPhone = client.phone
            }
        }
        updateDrafts()
    }

    fun applyClient(client: Client?) {
        if (client == null) {
            clientId = 0L
            updateDrafts()
            return
        }
        clientId = client.id
        clientName = client.name
        clientPhone = client.phone
        updateDrafts()
    }

    val contactPickerLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.StartActivityForResult(),
    ) { result ->
        if (result.resultCode == Activity.RESULT_OK) {
            result.data?.data?.let { contactUri ->
                try {
                    context.contentResolver.query(
                        contactUri,
                        arrayOf(
                            ContactsContract.CommonDataKinds.Phone.DISPLAY_NAME,
                            ContactsContract.CommonDataKinds.Phone.NUMBER,
                        ),
                        null,
                        null,
                        null,
                    )?.use { cursor ->
                        if (cursor.moveToFirst()) {
                            val nameIndex = cursor.getColumnIndex(ContactsContract.CommonDataKinds.Phone.DISPLAY_NAME)
                            val phoneIndex = cursor.getColumnIndex(ContactsContract.CommonDataKinds.Phone.NUMBER)
                            if (nameIndex >= 0) clientName = cursor.getString(nameIndex).orEmpty()
                            if (phoneIndex >= 0) {
                                clientPhone = cursor.getString(phoneIndex)
                                    .orEmpty()
                                    .replace(" ", "")
                                    .replace("-", "")
                            }
                            // اختيار من جهات الاتصال يفك الربط بمعرّف موكل محفوظ
                            clientId = 0L
                            updateDrafts()
                        }
                    }
                } catch (_: Exception) {
                }
            }
        }
    }

    fun openContactPicker() {
        try {
            val intent = Intent(Intent.ACTION_PICK, ContactsContract.CommonDataKinds.Phone.CONTENT_URI)
            contactPickerLauncher.launch(intent)
        } catch (_: Exception) {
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
        title = if (initial == null) {
            stringResource(R.string.office_file_form_add_title)
        } else {
            stringResource(R.string.office_file_form_edit_title)
        },
        confirmEnabled = fileNumber.isNotBlank() && title.isNotBlank(),
        onDismiss = onDismiss,
        onConfirm = {
            // تنسيق رقم الملف: إضافة أصفار من الشمال لجعله 4 أرقام إذا كان أقل
            val formattedFileNumber = fileNumber.trim().let { num ->
                // التحقق من أن الرقم يتكون من أرقام فقط
                if (num.all { it.isDigit() } && num.length in 1..3) {
                    num.padStart(4, '0')
                } else {
                    num
                }
            }
            val file = (initial ?: OfficeFile(fileNumber = "")).copy(
                fileNumber = formattedFileNumber,
                caseId = caseId.takeIf { it > 0 },
                caseNumber = caseNumber.trim(),
                caseYear = caseYear.trim(),
                title = title.trim(),
                caseType = caseType,
                court = court.trim(),
                clientId = clientId.takeIf { it > 0 },
                clientName = clientName.trim(),
                clientPhone = clientPhone.trim(),
                capacity = capacity,
                opponent = opponent.trim(),
                details = details.trim(),
                color = color.ifBlank { "general" },
            )
            scope.launch {
                val numberDup = vm.findDuplicateOfficeFile(file.fileNumber, file.id)
                if (numberDup != null) {
                    pendingFile = file
                    showNumberDuplicateWarning = true
                    return@launch
                }
                val contentDup = vm.findDuplicateOfficeFileContent(file.clientName, file.title, file.id)
                if (contentDup != null) {
                    pendingFile = file
                    showContentDuplicateWarning = true
                    return@launch
                }
                onSave(file)
                if (initial == null) vm.clearDraftOfficeFile()
                onDismiss()
            }
        },
    ) {
        // حقول مبنية على TextFieldState تحافظ على موضع العرض والمؤشر عند النقر
        // (إصلاح مشكلة القفز إلى بداية النصوص الطويلة) — انظر SyncedOutlinedTextField.
        com.josephlawyer.app.office.components.SyncedOutlinedTextField(
            value = fileNumber,
            onValueChange = { fileNumber = it; updateDrafts() },
            label = { com.josephlawyer.app.office.components.InputFieldLabel(stringResource(R.string.office_file_number_label)) },
            modifier = Modifier.fillMaxWidth().padding(vertical = 4.dp),
            singleLine = true,
            trailingIcon = {
                if (initial == null) {
                    IconButton(
                        onClick = {
                            scope.launch {
                                val generated = vm.generateNextOfficeFileNumber()
                                fileNumber = generated
                                updateDrafts()
                            }
                        },
                        colors = IconButtonDefaults.iconButtonColors(
                            containerColor = MaterialTheme.colorScheme.primaryContainer,
                        ),
                        modifier = Modifier.size(40.dp),
                    ) {
                        Icon(
                            Icons.Default.Refresh,
                            contentDescription = stringResource(R.string.office_file_regenerate_number_cd),
                            tint = MaterialTheme.colorScheme.primary,
                            modifier = Modifier.size(22.dp),
                        )
                    }
                }
            },
        )

        val selectedColor = OfficeFileColors.option(color)
        ExposedDropdownMenuBox(
            expanded = colorMenuExpanded,
            onExpandedChange = { colorMenuExpanded = it },
        ) {
            OutlinedTextField(
                value = "${selectedColor.emoji} ${stringResource(selectedColor.labelRes)}",
                onValueChange = {},
                readOnly = true,
                label = { com.josephlawyer.app.office.components.InputFieldLabel(stringResource(R.string.office_file_color_label)) },
                trailingIcon = { ExposedDropdownMenuDefaults.TrailingIcon(expanded = colorMenuExpanded) },
                modifier = Modifier.menuAnchor(MenuAnchorType.PrimaryNotEditable).fillMaxWidth(),
            )
            // ألوان القائمة من ثيم التطبيق (بلا أبيض قسري) لتتسق مع الوضع الداكن
            ExposedDropdownMenu(
                expanded = colorMenuExpanded,
                onDismissRequest = { colorMenuExpanded = false },
            ) {
                OfficeFileColors.options.forEach { option ->
                    DropdownMenuItem(
                        text = {
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Text(option.emoji, fontSize = 18.sp)
                                Spacer(Modifier.width(10.dp))
                                Text(
                                    stringResource(option.labelRes),
                                    color = MaterialTheme.colorScheme.onSurface,
                                    fontWeight = if (option.key == color) FontWeight.Bold else FontWeight.Normal,
                                )
                            }
                        },
                        onClick = {
                            color = option.key
                            colorMenuExpanded = false
                            updateDrafts()
                        },
                    )
                }
            }
        }

        ExposedDropdownMenuBox(
            expanded = caseMenuExpanded,
            onExpandedChange = { caseMenuExpanded = it },
        ) {
            val caseLabel = when {
                caseId > 0 -> {
                    val c = cases.firstOrNull { it.id == caseId }
                    if (c != null) caseOptionLabel(c) else stringResource(R.string.office_file_linked_case)
                }
                else -> stringResource(R.string.office_file_case_optional)
            }
            OutlinedTextField(
                value = caseLabel,
                onValueChange = {},
                readOnly = true,
                label = { com.josephlawyer.app.office.components.InputFieldLabel(stringResource(R.string.office_file_link_case_label)) },
                trailingIcon = { ExposedDropdownMenuDefaults.TrailingIcon(expanded = caseMenuExpanded) },
                modifier = Modifier.menuAnchor(MenuAnchorType.PrimaryNotEditable).fillMaxWidth(),
            )
            // ألوان القائمة من ثيم التطبيق (بلا أبيض قسري) لتتسق مع الوضع الداكن
            ExposedDropdownMenu(
                expanded = caseMenuExpanded,
                onDismissRequest = { caseMenuExpanded = false },
            ) {
                DropdownMenuItem(
                    text = { Text(stringResource(R.string.office_file_no_case), color = MaterialTheme.colorScheme.onSurface) },
                    onClick = {
                        applyCase(null)
                        caseMenuExpanded = false
                    },
                )
                cases.forEach { c ->
                    DropdownMenuItem(
                        text = {
                            Text(
                                caseOptionLabel(c),
                                color = MaterialTheme.colorScheme.onSurface,
                            )
                        },
                        onClick = {
                            applyCase(c)
                            caseMenuExpanded = false
                        },
                    )
                }
            }
        }

        Row(modifier = Modifier.fillMaxWidth()) {
            com.josephlawyer.app.office.components.SyncedOutlinedTextField(
                value = caseNumber,
                onValueChange = { caseNumber = it; updateDrafts() },
                label = { com.josephlawyer.app.office.components.InputFieldLabel(stringResource(R.string.case_form_case_number_label)) },
                modifier = Modifier.weight(1f).padding(end = 4.dp),
                singleLine = true,
            )
            com.josephlawyer.app.office.components.SyncedOutlinedTextField(
                value = caseYear,
                onValueChange = { caseYear = it; updateDrafts() },
                label = { com.josephlawyer.app.office.components.InputFieldLabel(stringResource(R.string.case_form_year_label)) },
                modifier = Modifier.weight(0.5f).padding(start = 4.dp),
                singleLine = true,
            )
        }

        AutoCompleteField(title, { title = it; updateDrafts() }, stringResource(R.string.case_form_subject_label), titleSuggestions)

        FieldLabel(stringResource(R.string.case_form_type_label))
        ChipSelector(caseTypes, caseType) { caseType = it; updateDrafts() }

        AutoCompleteField(court, { court = it; updateDrafts() }, stringResource(R.string.case_form_court_label), courtSuggestions)

        ExposedDropdownMenuBox(
            expanded = clientMenuExpanded,
            onExpandedChange = { clientMenuExpanded = it },
        ) {
            val clientLabel = when {
                clientId > 0 -> clientById[clientId]?.name
                    ?: clientName.ifBlank { stringResource(R.string.office_file_linked_client) }
                clientName.isNotBlank() -> clientName
                else -> stringResource(R.string.office_file_client_optional)
            }
            OutlinedTextField(
                value = clientLabel,
                onValueChange = {},
                readOnly = true,
                label = { com.josephlawyer.app.office.components.InputFieldLabel(stringResource(R.string.office_file_link_client_label)) },
                trailingIcon = { ExposedDropdownMenuDefaults.TrailingIcon(expanded = clientMenuExpanded) },
                modifier = Modifier.menuAnchor(MenuAnchorType.PrimaryNotEditable).fillMaxWidth(),
            )
            // ألوان القائمة من ثيم التطبيق (بلا أبيض قسري) لتتسق مع الوضع الداكن
            ExposedDropdownMenu(
                expanded = clientMenuExpanded,
                onDismissRequest = { clientMenuExpanded = false },
            ) {
                DropdownMenuItem(
                    text = { Text(stringResource(R.string.office_file_no_client), color = MaterialTheme.colorScheme.onSurface) },
                    onClick = {
                        applyClient(null)
                        if (clientName.isNotBlank() || clientPhone.isNotBlank()) {
                            // الإبقاء على الاسم/الهاتف المدخلين يدويًا
                        } else {
                            clientName = ""
                            clientPhone = ""
                        }
                        clientMenuExpanded = false
                        updateDrafts()
                    },
                )
                clients.forEach { c ->
                    DropdownMenuItem(
                        text = { Text(c.name, color = MaterialTheme.colorScheme.onSurface) },
                        onClick = {
                            applyClient(c)
                            clientMenuExpanded = false
                        },
                    )
                }
            }
        }

        com.josephlawyer.app.office.components.SyncedOutlinedTextField(
            value = clientName,
            onValueChange = {
                clientName = it
                // تعديل يدوي يفك الربط إن تغيّر الاسم عن الموكل المختار
                val linked = clientById[clientId]
                if (linked != null && linked.name != it.trim()) clientId = 0L
                updateDrafts()
            },
            label = { com.josephlawyer.app.office.components.InputFieldLabel(stringResource(R.string.office_file_client_name_label)) },
            modifier = Modifier.fillMaxWidth().padding(vertical = 4.dp),
            singleLine = true,
            trailingIcon = {
                IconButton(
                    onClick = { openContactPicker() },
                    colors = IconButtonDefaults.iconButtonColors(
                        containerColor = MaterialTheme.colorScheme.primaryContainer,
                    ),
                    modifier = Modifier.size(40.dp),
                ) {
                    Icon(
                        Icons.Default.ContactPhone,
                        contentDescription = stringResource(R.string.client_form_import_contact_cd),
                        tint = MaterialTheme.colorScheme.primary,
                        modifier = Modifier.size(22.dp),
                    )
                }
            },
        )

        com.josephlawyer.app.office.components.SyncedOutlinedTextField(
            value = clientPhone,
            onValueChange = { clientPhone = it; updateDrafts() },
            label = { com.josephlawyer.app.office.components.InputFieldLabel(stringResource(R.string.client_form_phone)) },
            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Phone),
            modifier = Modifier.fillMaxWidth().padding(vertical = 4.dp),
            singleLine = true,
            trailingIcon = {
                IconButton(
                    onClick = { openContactPicker() },
                    colors = IconButtonDefaults.iconButtonColors(
                        containerColor = MaterialTheme.colorScheme.primaryContainer,
                    ),
                    modifier = Modifier.size(40.dp),
                ) {
                    Icon(
                        Icons.Default.ContactPhone,
                        contentDescription = stringResource(R.string.client_form_import_contact_cd),
                        tint = MaterialTheme.colorScheme.primary,
                        modifier = Modifier.size(22.dp),
                    )
                }
            },
        )

        FieldLabel(stringResource(R.string.case_form_capacity_label))
        ChipSelector(capacityOptions, capacity) { capacity = it; updateDrafts() }

        AutoCompleteField(opponent, { opponent = it; updateDrafts() }, stringResource(R.string.case_form_opponent_label), opponentSuggestions)
        LabeledField(details, { details = it; updateDrafts() }, stringResource(R.string.case_form_details_label), singleLine = false, minLines = 2)
    }

    val duplicateFile = pendingFile
    if (showNumberDuplicateWarning && duplicateFile != null) {
        AlertDialog(
            onDismissRequest = {
                showNumberDuplicateWarning = false
                pendingFile = null
            },
            title = { Text(stringResource(R.string.office_file_duplicate_title)) },
            text = { Text(stringResource(R.string.office_file_duplicate_message, duplicateFile.fileNumber)) },
            confirmButton = {
                TextButton(
                    onClick = {
                        showNumberDuplicateWarning = false
                        pendingFile = null
                    },
                ) { Text(stringResource(R.string.common_cancel)) }
            },
            dismissButton = {},
        )
    }

    if (showContentDuplicateWarning && duplicateFile != null) {
        val file = duplicateFile
        AlertDialog(
            onDismissRequest = {
                showContentDuplicateWarning = false
                pendingFile = null
            },
            title = { Text(stringResource(R.string.office_file_content_duplicate_title)) },
            text = {
                Text(
                    stringResource(
                        R.string.office_file_content_duplicate_message,
                        file.clientName,
                        file.title,
                    ),
                )
            },
            confirmButton = {
                TextButton(
                    onClick = {
                        onSave(file)
                        if (initial == null) vm.clearDraftOfficeFile()
                        showContentDuplicateWarning = false
                        pendingFile = null
                        onDismiss()
                    },
                ) { Text(stringResource(R.string.case_form_save_anyway)) }
            },
            dismissButton = {
                TextButton(
                    onClick = {
                        showContentDuplicateWarning = false
                        pendingFile = null
                    },
                ) { Text(stringResource(R.string.common_cancel)) }
            },
        )
    }
}
