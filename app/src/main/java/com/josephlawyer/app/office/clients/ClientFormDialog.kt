/**
 * ClientFormDialog - مربع حوار نموذج الموكل
 * تمت إضافة ميزة جلب رقم الهاتف واسم الموكل من جهات الاتصال
 * عند النقر على أيقونة جهات الاتصال بجانب حقل رقم الهاتف
 */
package com.josephlawyer.app.office.clients
import android.app.Activity
import android.content.Intent
import android.provider.ContactsContract
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.ContactPhone
import androidx.compose.material.icons.filled.Contacts
import androidx.compose.material.icons.filled.Email
import androidx.compose.material.icons.filled.Person
import androidx.compose.material.icons.filled.Place
import androidx.compose.material.icons.filled.Work
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.IconButtonDefaults
import androidx.compose.material3.MaterialTheme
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
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import com.josephlawyer.app.R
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

@Composable
fun ClientFormDialog(initial: Client?, vm: AppViewModel, onDismiss: () -> Unit, onSave: (Client) -> Unit) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()

    // حالة تحذير التكرار
    var showDuplicateWarning by remember { mutableStateOf(false) }
    var pendingClient by remember { mutableStateOf<Client?>(null) }
    // حالة حوار تحديث ملف المكتب
    var showOfficeFileUpdateDialog by remember { mutableStateOf(false) }
    var pendingClientForOfficeUpdate by remember { mutableStateOf<Client?>(null) }

    // استخدام MutableState مباشرة لضمان إمكانية التعديل
    val nameState = if (initial != null) {
        remember { mutableStateOf(initial.name) }
    } else {
        vm.clientDraft.name
    }

    val phoneState = if (initial != null) {
        remember { mutableStateOf(initial.phone) }
    } else {
        vm.clientDraft.phone
    }

    val nationalIdState = if (initial != null) {
        remember { mutableStateOf(initial.nationalId) }
    } else {
        vm.clientDraft.nationalId
    }

    val addressState = if (initial != null) {
        remember { mutableStateOf(initial.address) }
    } else {
        vm.clientDraft.address
    }

    val emailState = if (initial != null) {
        remember { mutableStateOf(initial.email) }
    } else {
        vm.clientDraft.email
    }

    val notesState = if (initial != null) {
        remember { mutableStateOf(initial.notes) }
    } else {
        vm.clientDraft.notes
    }

    val typeState = if (initial != null) {
        remember { mutableStateOf(initial.type) }
    } else {
        vm.clientDraft.type
    }

    var addressSuggestions by remember { mutableStateOf(emptyList<String>()) }
    LaunchedEffect(Unit) {
        addressSuggestions = vm.addressSuggestions()
    }

    // === جلب رقم الهاتف واسم الموكل من جهات الاتصال ===

    // مشغّل منتقي جهات الاتصال عبر Intent النظامي.
    // لا نطلب READ_CONTACTS: منتقي جهات الاتصال يمنح التطبيق وصولًا مؤقتًا للجهة المختارة فقط.
    val contactPickerLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.StartActivityForResult()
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
                        null, null, null
                    )?.use { cursor ->
                        if (cursor.moveToFirst()) {
                            val nameIndex = cursor.getColumnIndex(ContactsContract.CommonDataKinds.Phone.DISPLAY_NAME)
                            val phoneIndex = cursor.getColumnIndex(ContactsContract.CommonDataKinds.Phone.NUMBER)

                            if (nameIndex >= 0) {
                                val contactName = cursor.getString(nameIndex)
                                nameState.value = contactName
                            }

                            if (phoneIndex >= 0) {
                                val contactPhone = cursor.getString(phoneIndex)
                                phoneState.value = contactPhone.replace(" ", "").replace("-", "")
                            }
                        }
                    }
                } catch (_: Exception) {}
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

    FormSheet(
        title = if (initial == null) stringResource(R.string.client_form_add_title) else stringResource(R.string.client_form_edit_title),
        titleIcon = Icons.Default.Person,
        confirmEnabled = nameState.value.isNotBlank(),
        onDismiss = {
            onDismiss()
        },
        onConfirm = {
            val client = (initial ?: Client(name = "")).copy(
                name = nameState.value.trim(),
                phone = phoneState.value.trim(),
                email = emailState.value.trim(),
                nationalId = nationalIdState.value.trim(),
                address = addressState.value.trim(),
                notes = notesState.value.trim(),
                type = typeState.value,
            )
            // فحص التكرار قبل الحفظ
            scope.launch {
                val duplicate = vm.findDuplicateClient(client.name, client.id)
                if (duplicate != null) {
                    pendingClient = client
                    showDuplicateWarning = true
                } else {
                    // عند التعديل: التحقق من وجود ملفات مكتب مرتبطة
                    if (initial != null && client.id > 0 && vm.hasOfficeFilesForClient(client.id)) {
                        pendingClientForOfficeUpdate = client
                        showOfficeFileUpdateDialog = true
                    } else {
                        onSave(client)
                        if (initial == null) vm.clearDraftClient()
                        onDismiss()
                    }
                }
            }
        },
    ) {
        // === حقل الاسم الكامل مع أيقونة جلب من جهات الاتصال ===
        // حقل مبني على TextFieldState يحافظ على موضع العرض والمؤشر عند النقر.
        com.josephlawyer.app.office.components.SyncedOutlinedTextField(
            value = nameState.value,
            onValueChange = { nameState.value = it },
            label = { com.josephlawyer.app.office.components.InputFieldLabel(stringResource(R.string.client_form_full_name)) },
            modifier = Modifier.fillMaxWidth().padding(vertical = 4.dp),
            singleLine = true,
            leadingIcon = {
                Icon(Icons.Default.Person, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
            },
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
        FieldLabel(stringResource(R.string.client_form_type))
        ChipSelector(listOf("فرد", "شركة"), typeState.value) { typeState.value = it }

        // === حقل رقم الهاتف مع أيقونة جلب من جهات الاتصال ===
        com.josephlawyer.app.office.components.SyncedOutlinedTextField(
            value = phoneState.value,
            onValueChange = { phoneState.value = it },
            label = { com.josephlawyer.app.office.components.InputFieldLabel(stringResource(R.string.client_form_phone)) },
            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Phone),
            modifier = Modifier.fillMaxWidth().padding(vertical = 4.dp),
            singleLine = true,
            leadingIcon = {
                Icon(Icons.Default.Contacts, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
            },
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

        LabeledField(
            nationalIdState.value,
            { nationalIdState.value = it },
            stringResource(R.string.client_form_work),
            leadingIcon = Icons.Default.Work,
        )
        AutoCompleteField(
            addressState.value,
            { addressState.value = it },
            stringResource(R.string.client_form_address),
            addressSuggestions,
            leadingIcon = Icons.Default.Place,
        )
        LabeledField(
            emailState.value,
            { emailState.value = it },
            stringResource(R.string.client_form_email),
            KeyboardType.Email,
            leadingIcon = Icons.Default.Email,
        )
        LabeledField(notesState.value, { notesState.value = it }, stringResource(R.string.client_form_notes), singleLine = false, minLines = 2)
    }

    // نافذة تحذير التكرار
    val duplicateClient = pendingClient
    if (showDuplicateWarning && duplicateClient != null) {
        AlertDialog(
            onDismissRequest = {
                showDuplicateWarning = false
                pendingClient = null
            },
            title = { Text(stringResource(R.string.client_form_duplicate_title)) },
            text = { Text(stringResource(R.string.client_form_duplicate_message, duplicateClient.name)) },
            confirmButton = {
                TextButton(onClick = {
                    val client = duplicateClient
                    // عند التعديل: التحقق من وجود ملفات مكتب مرتبطة
                    scope.launch {
                        if (initial != null && client.id > 0 && vm.hasOfficeFilesForClient(client.id)) {
                            pendingClientForOfficeUpdate = client
                            showOfficeFileUpdateDialog = true
                        } else {
                            onSave(client)
                            if (initial == null) vm.clearDraftClient()
                            onDismiss()
                        }
                    }
                    showDuplicateWarning = false
                    pendingClient = null
                }) { Text(stringResource(R.string.client_form_save_anyway)) }
            },
            dismissButton = {
                TextButton(onClick = {
                    showDuplicateWarning = false
                    pendingClient = null
                }) { Text(stringResource(R.string.common_cancel)) }
            },
        )
    }

    // حوار تحديث ملف المكتب عند تعديل بيانات الموكل
    val clientToSave = pendingClientForOfficeUpdate
    if (showOfficeFileUpdateDialog && clientToSave != null) {
        AlertDialog(
            onDismissRequest = {
                showOfficeFileUpdateDialog = false
                onSave(clientToSave)
                if (initial == null) vm.clearDraftClient()
                pendingClientForOfficeUpdate = null
                onDismiss()
            },
            title = { Text(stringResource(R.string.office_file_update_dialog_title)) },
            text = { Text(stringResource(R.string.office_file_update_dialog_message)) },
            confirmButton = {
                TextButton(onClick = {
                    showOfficeFileUpdateDialog = false
                    vm.saveClientAndUpdateOfficeFiles(clientToSave)
                    if (initial == null) vm.clearDraftClient()
                    pendingClientForOfficeUpdate = null
                    onDismiss()
                }) { Text(stringResource(R.string.common_yes)) }
            },
            dismissButton = {
                TextButton(onClick = {
                    showOfficeFileUpdateDialog = false
                    onSave(clientToSave)
                    if (initial == null) vm.clearDraftClient()
                    pendingClientForOfficeUpdate = null
                    onDismiss()
                }) { Text(stringResource(R.string.common_no)) }
            },
        )
    }
}
