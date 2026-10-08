package com.josephlawyer.app.office.notes.ui.quicknote

import android.content.Context
import android.os.Bundle
import android.widget.Toast
import androidx.activity.ComponentActivity
import androidx.activity.compose.BackHandler
import androidx.activity.compose.setContent
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.EditNote
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.lifecycleScope
import com.josephlawyer.app.R
import com.josephlawyer.app.core.data.LawyerSettings
import com.josephlawyer.app.core.ui.theme.AjnedhAppTheme
import com.josephlawyer.app.core.util.SessionLocale
import com.josephlawyer.app.office.components.FieldLabel
import com.josephlawyer.app.office.notes.data.local.NotesDatabase
import com.josephlawyer.app.office.notes.data.model.Note
import com.josephlawyer.app.office.notes.data.model.NotesCategoryKeys
import com.josephlawyer.app.office.notes.notification.OngoingNotificationHelper
import com.josephlawyer.app.office.notes.util.DateUtils
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

class QuickNoteActivity : ComponentActivity() {

    override fun attachBaseContext(newBase: Context) {
        SessionLocale.bootstrap(newBase)
        super.attachBaseContext(SessionLocale.wrap(newBase))
    }


    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)

        // تثبيت أبعاد النافذة بملء الشاشة لمنع إعادة التقدير الاهتزازي من WindowManager
        window.setLayout(
            android.view.ViewGroup.LayoutParams.MATCH_PARENT,
            android.view.ViewGroup.LayoutParams.MATCH_PARENT
        )
        androidx.core.view.WindowCompat.setDecorFitsSystemWindows(window, false)

        setContent {
            val dark by LawyerSettings.getDarkMode(this).collectAsStateWithLifecycle(initialValue = false)
            AjnedhAppTheme(darkTheme = dark) {
                CompositionLocalProvider(LocalLayoutDirection provides SessionLocale.layoutDirection()) {
                    QuickNoteDialogScreen(
                        onDismiss = { finish() },
                        onSaveNote = { title, content, _, _ ->
                            saveNoteAndFinish(title, content, NotesCategoryKeys.QUICK, 0)
                        }
                    )
                }
            }
        }
    }

    private fun saveNoteAndFinish(
        title: String,
        content: String,
        category: String,
        colorTag: Int
    ) {
        if (content.isBlank() && title.isBlank()) {
            Toast.makeText(this, getString(R.string.note_empty_warning), Toast.LENGTH_SHORT).show()
            return
        }

        lifecycleScope.launch(Dispatchers.IO) {
            val db = NotesDatabase.getDatabase(applicationContext)
            val gregorian = DateUtils.getGregorianCompact(context = applicationContext)
            val hijri = DateUtils.getHijriCompact(context = applicationContext)

            val newNote = Note(
                title = title.trim(),
                content = content.trim(),
                category = category,
                colorTag = colorTag,
                gregorianDate = gregorian,
                hijriDate = hijri,
                createdAt = System.currentTimeMillis(),
                updatedAt = System.currentTimeMillis()
            )

            db.noteDao().insertNote(newNote)

            withContext(Dispatchers.Main) {
                Toast.makeText(
                    this@QuickNoteActivity,
                    getString(R.string.note_saved_successfully),
                    Toast.LENGTH_SHORT
                ).show()

                // Ensure ongoing notification is active and up to date
                OngoingNotificationHelper.showOrUpdateNotification(applicationContext)

                finish()
            }
        }
    }
}

val NOTE_CARD_COLORS = listOf(
    Color(0xFF0F4C5C), // Emerald teal (brand)
    Color(0xFF8D6E63), // Warm mocca
    Color(0xFF5C6BC0), // Indigo
    Color(0xFF2E7D32), // Forest green
    Color(0xFFC2185B), // Berry rose
    Color(0xFFD97706)  // Warm amber
)

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun QuickNoteDialogScreen(
    onDismiss: () -> Unit,
    onSaveNote: (title: String, content: String, category: String, colorTag: Int) -> Unit
) {
    var title by remember { mutableStateOf("") }
    var content by remember { mutableStateOf("") }
    val selectedCategory = NotesCategoryKeys.QUICK
    val selectedColorIndex = 0
    var showError by remember { mutableStateOf(false) }

    val focusRequester = remember { FocusRequester() }
    val context = LocalContext.current
    val hijriToday = remember { DateUtils.getHijriCompact(context = context) }
    val gregorianToday = remember { DateUtils.getGregorianCompact(context = context) }

    val canSave = title.trim().isNotBlank() || content.trim().isNotBlank()

    // حماية الخروج العرضي بزر الرجوع إذا كانت هناك بيانات مكتوبة (نفس خصائص نافذة الأعمال الإدارية FormSheet)
    var lastBackAt by remember { mutableLongStateOf(0L) }
    fun handleBackDismiss() {
        val now = System.currentTimeMillis()
        if (now - lastBackAt <= 2000L || !canSave) {
            onDismiss()
        } else {
            lastBackAt = now
            Toast.makeText(context, "انقر مرة أخرى للخروج", Toast.LENGTH_SHORT).show()
        }
    }
    BackHandler { handleBackDismiss() }

    LaunchedEffect(Unit) {
        try {
            focusRequester.requestFocus()
        } catch (_: Exception) {}
    }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(androidx.compose.ui.graphics.Color(0x88000000))
            .imePadding()
            .clickable(
                interactionSource = remember { MutableInteractionSource() },
                indication = null,
                onClick = { handleBackDismiss() }
            ),
        contentAlignment = Alignment.Center
    ) {
        // بطاقة النافذة المنبثقة بتنسيق وخصائص ثابتة مطابقة لـ FormSheet
        Surface(
            shape = RoundedCornerShape(24.dp),
            color = MaterialTheme.colorScheme.surface,
            tonalElevation = 6.dp,
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp, vertical = 24.dp)
                .heightIn(max = 640.dp)
                .navigationBarsPadding()
                .clickable(
                    interactionSource = remember { MutableInteractionSource() },
                    indication = null,
                    onClick = { /* منع الإغلاق عند النقر داخل البطاقة */ }
                )
                .testTag("quick_note_card"),
        ) {
            Column(modifier = Modifier.fillMaxWidth()) {
                // رأس النافذة: الأيقونة والعنوان والتاريخ وزر الإغلاق (ثابت في الأعلى)
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 20.dp, vertical = 12.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Surface(
                            shape = CircleShape,
                            color = MaterialTheme.colorScheme.primaryContainer,
                            modifier = Modifier.size(38.dp)
                        ) {
                            Box(contentAlignment = Alignment.Center) {
                                Icon(
                                    imageVector = Icons.Default.EditNote,
                                    contentDescription = null,
                                    tint = MaterialTheme.colorScheme.onPrimaryContainer,
                                    modifier = Modifier.size(22.dp)
                                )
                            }
                        }

                        Column {
                            Text(
                                text = stringResource(R.string.quick_note_title),
                                style = MaterialTheme.typography.titleMedium.copy(
                                    fontWeight = FontWeight.Bold,
                                    fontSize = 17.sp
                                ),
                                color = MaterialTheme.colorScheme.onSurface
                            )
                            Text(
                                text = "$hijriToday • $gregorianToday",
                                style = MaterialTheme.typography.bodySmall.copy(fontSize = 10.sp),
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                            )
                        }
                    }

                    IconButton(onClick = { handleBackDismiss() }) {
                        Icon(
                            imageVector = Icons.Default.Close,
                            contentDescription = stringResource(R.string.action_cancel),
                            tint = MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.size(20.dp)
                        )
                    }
                }

                HorizontalDivider(color = MaterialTheme.colorScheme.surfaceVariant)

                // محتوى الحقول القابل للتمرير: يأخذ المساحة المتبقية فقط (weight)
                // بحيث تبقى الأزرار مثبتة تمامًا في الأسفل، ويتحرك التمرير تلقائيًا ليُظهر سطر المؤشر دائمًا
                val scrollState = rememberScrollState()
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .weight(1f, fill = false)
                        .verticalScroll(scrollState)
                        .padding(horizontal = 20.dp, vertical = 12.dp)
                ) {
                    FieldLabel(stringResource(R.string.quick_note_title_hint))
                    OutlinedTextField(
                        value = title,
                        onValueChange = { title = it },
                        placeholder = {
                            Text(
                                text = stringResource(R.string.quick_note_title_hint),
                                style = MaterialTheme.typography.bodyMedium
                            )
                        },
                        modifier = Modifier
                            .fillMaxWidth()
                            .focusRequester(focusRequester)
                            .testTag("quick_note_title_input"),
                        shape = RoundedCornerShape(12.dp),
                        singleLine = true,
                        colors = OutlinedTextFieldDefaults.colors(
                            focusedBorderColor = MaterialTheme.colorScheme.primary,
                            unfocusedBorderColor = MaterialTheme.colorScheme.outlineVariant
                        )
                    )

                    Spacer(modifier = Modifier.height(10.dp))

                    FieldLabel(stringResource(R.string.quick_note_hint))
                    OutlinedTextField(
                        value = content,
                        onValueChange = {
                            content = it
                            if (showError && it.isNotBlank()) showError = false
                        },
                        placeholder = {
                            Text(
                                text = stringResource(R.string.quick_note_hint),
                                style = MaterialTheme.typography.bodyMedium
                            )
                        },
                        isError = showError,
                        supportingText = if (showError) {
                            { Text(text = stringResource(R.string.note_empty_warning)) }
                        } else null,
                        modifier = Modifier
                            .fillMaxWidth()
                            .heightIn(min = 130.dp, max = 240.dp)
                            .testTag("quick_note_content_input"),
                        shape = RoundedCornerShape(12.dp),
                        minLines = 4,
                        maxLines = 8,
                        colors = OutlinedTextFieldDefaults.colors(
                            focusedBorderColor = MaterialTheme.colorScheme.primary,
                            unfocusedBorderColor = MaterialTheme.colorScheme.outlineVariant
                        )
                    )
                }

                HorizontalDivider(color = MaterialTheme.colorScheme.surfaceVariant)

                // أزرار الإجراءات (حفظ، إلغاء) مثبتة دائمًا في أسفل النافذة ولا تختفي إطلاقًا
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 20.dp, vertical = 12.dp),
                    horizontalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    OutlinedButton(
                        onClick = onDismiss,
                        modifier = Modifier
                            .weight(1f)
                            .height(48.dp)
                            .testTag("quick_note_cancel_button"),
                        shape = RoundedCornerShape(12.dp)
                    ) {
                        Text(
                            text = stringResource(R.string.action_cancel),
                            style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.Bold)
                        )
                    }

                    Button(
                        enabled = canSave,
                        onClick = {
                            if (canSave) {
                                onSaveNote(title.trim(), content.trim(), selectedCategory, selectedColorIndex)
                            } else {
                                showError = true
                            }
                        },
                        modifier = Modifier
                            .weight(1f)
                            .height(48.dp)
                            .testTag("quick_note_save_button"),
                        shape = RoundedCornerShape(12.dp),
                    ) {
                        Text(
                            text = stringResource(R.string.action_save),
                            style = MaterialTheme.typography.labelLarge.copy(
                                fontWeight = FontWeight.Bold,
                            )
                        )
                    }
                }
            }
        }
    }
}
