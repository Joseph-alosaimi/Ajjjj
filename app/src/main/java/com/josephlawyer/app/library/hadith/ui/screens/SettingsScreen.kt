package com.josephlawyer.app.library.hadith.ui.screens
import com.josephlawyer.app.R

import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.DeleteSweep
import androidx.compose.material.icons.filled.Download
import androidx.compose.material.icons.filled.FileDownload
import androidx.compose.material.icons.filled.FileUpload
import androidx.compose.material.icons.filled.Info
import androidx.compose.material.icons.filled.Language
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Save
import androidx.compose.material.icons.filled.Storage
import androidx.compose.material.icons.filled.TextFields
import androidx.compose.material.icons.filled.Update
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CenterAlignedTopAppBar
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Slider
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.josephlawyer.app.library.hadith.data.BookCatalog
import com.josephlawyer.app.library.hadith.data.DisplayMode
import com.josephlawyer.app.library.hadith.data.toArabicDigits
import com.josephlawyer.app.library.hadith.ui.components.formatBytes
import com.josephlawyer.app.library.hadith.viewmodel.HadithViewModel
import com.josephlawyer.app.core.ui.components.settings.SettingsSectionTitle

@OptIn(androidx.compose.material3.ExperimentalMaterial3Api::class)
@Composable
fun SettingsScreen(
    viewModel: HadithViewModel,
    onBack: () -> Unit = {},
) {
    val localBooks by viewModel.localBooks.collectAsState()
    val checking by viewModel.checkingUpdates.collectAsState()
    val updates by viewModel.availableUpdates.collectAsState()
    val themeMode by viewModel.themeMode.collectAsState()
    val arabicFontScale by viewModel.arabicFontScale.collectAsState()
    val englishFontScale by viewModel.englishFontScale.collectAsState()
    val arabicFontFamily by viewModel.arabicFontFamily.collectAsState()
    val displayMode by viewModel.displayMode.collectAsState()
    val viewMode by viewModel.viewMode.collectAsState()
    val searchEnglish by viewModel.searchEnglish.collectAsState()
    val showDiacritics by viewModel.showDiacritics.collectAsState()
    val favorites by viewModel.favorites.collectAsState()
    val history by viewModel.history.collectAsState()
    var showDeleteAll by remember { mutableStateOf(false) }
    var deleteTargetKey by remember { mutableStateOf<String?>(null) }
    // 0 = الأحاديث المحفوظة، 1 = سجل المشاهدات
    var clearBookmarksTarget by remember { mutableStateOf<Int?>(null) }
    val totalBytes = localBooks.values.sumOf { it.bytes }

    val exportLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.CreateDocument("application/json"),
    ) { uri -> if (uri != null) viewModel.exportBookmarksTo(uri) }

    val importLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenDocument(),
    ) { uri -> if (uri != null) viewModel.importBookmarksFrom(uri) }

    Scaffold(
        contentWindowInsets = WindowInsets(0, 0, 0, 0),
        topBar = {
            CenterAlignedTopAppBar(
                title = { Text(stringResource(R.string.hadith_settings_title)) },
                navigationIcon = {
                    IconButton(onClick = onBack) {
                        Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = stringResource(R.string.hadith_cd_back))
                    }
                },
            )
        },
    ) { padding ->
        LazyColumn(
            modifier = Modifier.padding(padding).fillMaxSize(),
            contentPadding = PaddingValues(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            // Display Language Section
            item { SectionTitle(stringResource(R.string.hadith_section_display_lang), stringResource(R.string.hadith_section_display_lang_sub)) }
            item {
                Card(shape = RoundedCornerShape(20.dp), colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainerLow)) {
                    Column(Modifier.padding(17.dp)) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Icon(Icons.Default.Language, null, tint = MaterialTheme.colorScheme.primary)
                            Text(stringResource(R.string.hadith_display_method), Modifier.padding(start = 10.dp), style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                        }
                        Row(Modifier.fillMaxWidth().padding(top = 12.dp), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                            DisplayMode.entries.forEach { mode ->
                                FilterChip(
                                    selected = displayMode == mode,
                                    onClick = { viewModel.setDisplayMode(mode) },
                                    label = { Text(mode.labelAr, maxLines = 1) },
                                    modifier = Modifier.weight(1f),
                                )
                            }
                        }
                        
                        HorizontalDivider(modifier = Modifier.padding(vertical = 14.dp), color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.5f))
                        
                        Text(stringResource(R.string.hadith_list_shape), style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                        Row(Modifier.fillMaxWidth().padding(top = 8.dp), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                            listOf("cards" to stringResource(R.string.hadith_list_cards), "continuous" to stringResource(R.string.hadith_list_continuous)).forEach { (mode, label) ->
                                FilterChip(
                                    selected = viewMode == mode,
                                    onClick = { viewModel.setViewMode(mode) },
                                    label = { Text(label) },
                                    modifier = Modifier.weight(1f),
                                )
                            }
                        }

                        Row(
                            Modifier.fillMaxWidth().padding(top = 14.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween,
                        ) {
                            Column(Modifier.weight(1f)) {
                                Text(stringResource(R.string.hadith_show_tashkeel), style = MaterialTheme.typography.bodyMedium)
                                Text(stringResource(R.string.hadith_tashkeel_desc), style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                            }
                            Switch(checked = showDiacritics, onCheckedChange = viewModel::setShowDiacritics)
                        }
                    }
                }
            }

            // Font Sizes Section
            item { SectionTitle(stringResource(R.string.hadith_fonts), stringResource(R.string.hadith_fonts_sub)) }
            item {
                Card(shape = RoundedCornerShape(20.dp), colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainerLow)) {
                    Column(Modifier.padding(17.dp)) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Icon(Icons.Default.TextFields, null, tint = MaterialTheme.colorScheme.primary)
                            Text(stringResource(R.string.hadith_arabic_font), Modifier.padding(start = 10.dp), style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                        }
                        Row(Modifier.fillMaxWidth().padding(top = 12.dp, bottom = 12.dp), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                            listOf("default" to stringResource(R.string.hadith_font_default), "amiri" to stringResource(R.string.hadith_font_amiri)).forEach { (family, label) ->
                                FilterChip(
                                    selected = arabicFontFamily == family,
                                    onClick = { viewModel.setArabicFontFamily(family) },
                                    label = { Text(label) },
                                    modifier = Modifier.weight(1f),
                                )
                            }
                        }

                        HorizontalDivider(modifier = Modifier.padding(vertical = 14.dp), color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.5f))

                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Icon(Icons.Default.TextFields, null, tint = MaterialTheme.colorScheme.primary)
                            Text(stringResource(R.string.hadith_arabic_size), Modifier.padding(start = 10.dp), style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                        }
                        Text(
                            when { arabicFontScale < 0.95f -> stringResource(R.string.hadith_font_small); arabicFontScale > 1.15f -> stringResource(R.string.hadith_font_large); else -> stringResource(R.string.hadith_font_medium) },
                            Modifier.padding(top = 4.dp),
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                        Slider(arabicFontScale, viewModel::setArabicFontScale, valueRange = 0.7f..1.6f, steps = 7)
                        Text(
                            stringResource(R.string.hadith_sample_text),
                            style = MaterialTheme.typography.bodyLarge.copy(fontSize = MaterialTheme.typography.bodyLarge.fontSize * arabicFontScale),
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )

                        HorizontalDivider(modifier = Modifier.padding(vertical = 14.dp), color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.5f))

                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Icon(Icons.Default.TextFields, null, tint = MaterialTheme.colorScheme.secondary)
                            Text("English Font Size", Modifier.padding(start = 10.dp), style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                        }
                        Text(
                            when { englishFontScale < 0.95f -> "Small"; englishFontScale > 1.15f -> "Large"; else -> "Medium" },
                            Modifier.padding(top = 4.dp),
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                        Slider(englishFontScale, viewModel::setEnglishFontScale, valueRange = 0.7f..1.6f, steps = 7)
                        Text(
                            "Actions are judged by intentions, and every person will get what they intended.",
                            style = MaterialTheme.typography.bodyLarge.copy(fontSize = MaterialTheme.typography.bodyLarge.fontSize * englishFontScale),
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                }
            }

            // Book Files Section
            item { SectionTitle(stringResource(R.string.hadith_book_files), stringResource(R.string.hadith_book_files_sub)) }
            item {
                Card(shape = RoundedCornerShape(22.dp), colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.primaryContainer)) {
                    Row(Modifier.fillMaxWidth().padding(18.dp), verticalAlignment = Alignment.CenterVertically) {
                        Surface(color = MaterialTheme.colorScheme.surface.copy(alpha = 0.55f), shape = RoundedCornerShape(15.dp)) {
                            Icon(Icons.Default.Storage, null, Modifier.padding(12.dp), tint = MaterialTheme.colorScheme.primary)
                        }
                        Column(Modifier.padding(start = 13.dp).weight(1f)) {
                            HadithSectionTitle(stringResource(R.string.hadith_local_storage))
                            Text(
                                stringResource(R.string.hadith_books_of_nine, localBooks.size.toString().toArabicDigits(), formatBytes(totalBytes)),
                                style = MaterialTheme.typography.bodyMedium,
                                color = MaterialTheme.colorScheme.onPrimaryContainer.copy(alpha = 0.78f),
                            )
                        }
                        Icon(Icons.Default.CheckCircle, null, tint = MaterialTheme.colorScheme.primary)
                    }
                }
            }
            item {
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    Button(onClick = viewModel::checkAllUpdates, enabled = !checking, modifier = Modifier.weight(1f)) {
                        if (checking) CircularProgressIndicator(Modifier.padding(end = 8.dp), strokeWidth = 2.dp)
                        else Icon(Icons.Default.Refresh, null)
                        Text(if (checking) stringResource(R.string.hadith_checking) else stringResource(R.string.hadith_check_updates), Modifier.padding(start = 7.dp))
                    }
                    OutlinedButton(onClick = { showDeleteAll = true }, enabled = localBooks.isNotEmpty(), modifier = Modifier.weight(1f)) {
                        Icon(Icons.Default.DeleteSweep, null)
                        Text(stringResource(R.string.hadith_delete_all), Modifier.padding(start = 7.dp))
                    }
                }
            }
            if (localBooks.isEmpty()) {
                item {
                    Card(colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainerLow), shape = RoundedCornerShape(18.dp)) {
                        Row(Modifier.fillMaxWidth().padding(17.dp), verticalAlignment = Alignment.CenterVertically) {
                            Icon(Icons.Default.Download, null, tint = MaterialTheme.colorScheme.onSurfaceVariant)
                            Text(stringResource(R.string.hadith_no_files_yet), Modifier.padding(start = 10.dp), color = MaterialTheme.colorScheme.onSurfaceVariant)
                        }
                    }
                }
            } else {
                items(localBooks.values.toList(), key = { it.bookKey }) { local ->
                    val book = BookCatalog.find(local.bookKey) ?: return@items
                    val updateAvailable = book.key in updates
                    Card(
                        shape = RoundedCornerShape(18.dp),
                        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainerLow),
                        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.55f)),
                    ) {
                        Row(Modifier.fillMaxWidth().padding(14.dp), verticalAlignment = Alignment.CenterVertically) {
                            Icon(
                                if (updateAvailable) Icons.Default.Update else Icons.Default.CheckCircle,
                                null,
                                tint = if (updateAvailable) MaterialTheme.colorScheme.tertiary else MaterialTheme.colorScheme.primary,
                            )
                            Column(Modifier.padding(start = 11.dp).weight(1f)) {
                                Text(book.title, fontWeight = FontWeight.SemiBold, maxLines = 1, overflow = TextOverflow.Ellipsis)
                                Text(
                                    if (updateAvailable) stringResource(R.string.hadith_update_size, formatBytes(local.bytes)) else stringResource(R.string.hadith_updated_size, formatBytes(local.bytes)),
                                    style = MaterialTheme.typography.labelMedium,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                )
                            }
                            if (updateAvailable) IconButton(onClick = { viewModel.refreshBook(book.key) }) { Icon(Icons.Default.Refresh, stringResource(R.string.hadith_update_cd)) }
                            IconButton(onClick = { deleteTargetKey = book.key }) { Icon(Icons.Default.Delete, stringResource(R.string.hadith_delete_cd), tint = MaterialTheme.colorScheme.error) }
                        }
                    }
                }
            }

            // المحفوظات والنسخة الاحتياطية
            item { SectionTitle(stringResource(R.string.hadith_backup_section), stringResource(R.string.hadith_backup_sub)) }
            item {
                Card(shape = RoundedCornerShape(20.dp), colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainerLow)) {
                    Column(Modifier.padding(17.dp)) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Icon(Icons.Default.Save, null, tint = MaterialTheme.colorScheme.primary)
                            Text(
                                stringResource(R.string.hadith_backup_json),
                                Modifier.padding(start = 10.dp),
                                style = MaterialTheme.typography.titleMedium,
                                fontWeight = FontWeight.Bold,
                            )
                        }
                        Text(
                            stringResource(R.string.hadith_backup_desc, favorites.size.toString().toArabicDigits(), history.size.toString().toArabicDigits()),
                            Modifier.padding(top = 8.dp),
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                        Button(
                            onClick = { exportLauncher.launch(viewModel.suggestedBackupFileName()) },
                            modifier = Modifier.fillMaxWidth().padding(top = 12.dp),
                        ) {
                            Icon(Icons.Default.FileUpload, null)
                            Text(stringResource(R.string.hadith_export_json), Modifier.padding(start = 7.dp))
                        }
                        OutlinedButton(
                            onClick = {
                                importLauncher.launch(arrayOf("application/json", "text/plain", "text/json", "*/*"))
                            },
                            modifier = Modifier.fillMaxWidth().padding(top = 8.dp),
                        ) {
                            Icon(Icons.Default.FileDownload, null)
                            Text(stringResource(R.string.hadith_import_json), Modifier.padding(start = 7.dp))
                        }

                        HorizontalDivider(modifier = Modifier.padding(vertical = 14.dp), color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.5f))

                        HadithSectionTitle(stringResource(R.string.hadith_clear_saved_section))
                        Text(
                            stringResource(R.string.hadith_clear_saved_hint),
                            Modifier.padding(top = 4.dp),
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                        Row(Modifier.fillMaxWidth().padding(top = 10.dp), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                            OutlinedButton(
                                onClick = { clearBookmarksTarget = 0 },
                                enabled = favorites.isNotEmpty(),
                                modifier = Modifier.weight(1f),
                            ) {
                                Icon(Icons.Default.DeleteSweep, null)
                                Text(stringResource(R.string.hadith_saved_tab), Modifier.padding(start = 6.dp), maxLines = 1)
                            }
                            OutlinedButton(
                                onClick = { clearBookmarksTarget = 1 },
                                enabled = history.isNotEmpty(),
                                modifier = Modifier.weight(1f),
                            ) {
                                Icon(Icons.Default.DeleteSweep, null)
                                Text(stringResource(R.string.hadith_history_tab), Modifier.padding(start = 6.dp), maxLines = 1)
                            }
                        }
                    }
                }
            }

            // Search Settings
            item { SectionTitle(stringResource(R.string.hadith_search_settings), stringResource(R.string.hadith_search_settings_sub)) }
            item {
                Card(shape = RoundedCornerShape(20.dp), colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainerLow)) {
                    Column(Modifier.padding(17.dp)) {
                        Row(
                            Modifier.fillMaxWidth(),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween,
                        ) {
                            Column(Modifier.weight(1f)) {
                                Text(stringResource(R.string.hadith_search_english), style = MaterialTheme.typography.bodyMedium, fontWeight = FontWeight.Medium)
                                Text(stringResource(R.string.hadith_search_english_desc), style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                            }
                            Switch(checked = searchEnglish, onCheckedChange = viewModel::setSearchEnglish)
                        }
                    }
                }
            }

            // Theme Section
            item { SectionTitle(stringResource(R.string.hadith_reading_experience), stringResource(R.string.hadith_appearance_sub)) }
            item {
                Card(shape = RoundedCornerShape(20.dp), colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainerLow)) {
                    Column(Modifier.padding(17.dp)) {
                        HadithSectionTitle(stringResource(R.string.hadith_app_theme))
                        Row(Modifier.fillMaxWidth().padding(top = 10.dp), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            listOf("system" to stringResource(R.string.hadith_theme_system), "light" to stringResource(R.string.hadith_theme_light), "dark" to stringResource(R.string.hadith_theme_dark)).forEach { (mode, label) ->
                                FilterChip(themeMode == mode, { viewModel.setThemeMode(mode) }, { Text(label) }, modifier = Modifier.weight(1f))
                            }
                        }
                    }
                }
            }

            // About Section
            item {
                Card(shape = RoundedCornerShape(20.dp), colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.secondaryContainer)) {
                    Row(Modifier.fillMaxWidth().padding(17.dp), verticalAlignment = Alignment.Top) {
                        Icon(Icons.Default.Info, null, tint = MaterialTheme.colorScheme.secondary)
                        Column(Modifier.padding(start = 11.dp)) {
                            Text(stringResource(R.string.hadith_about), fontWeight = FontWeight.Bold)
                            Text(
                                "يحمّل جامع الكتب التسعة كل كتاب عند الحاجة فقط، ويحفظه للبحث والقراءة دون اتصال. يدعم العرض بالعربية والإنجليزية مع تحكم مستقل بحجم كل خط.",
                                Modifier.padding(top = 5.dp),
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSecondaryContainer.copy(alpha = 0.8f),
                            )
                        }
                    }
                }
            }
        }
    }

    clearBookmarksTarget?.let { target ->
        AlertDialog(
            onDismissRequest = { clearBookmarksTarget = null },
            icon = { Icon(Icons.Default.DeleteSweep, null, tint = MaterialTheme.colorScheme.error) },
            title = { Text(if (target == 0) "مسح كل الأحاديث المحفوظة؟" else "مسح سجل المشاهدات؟") },
            text = {
                Text(
                    if (target == 0) {
                        "سيتم مسح ${favorites.size.toString().toArabicDigits()} حديثًا محفوظًا فقط. لن يتأثر سجل المشاهدات ولا ملفات الكتب."
                    } else {
                        "سيتم مسح ${history.size.toString().toArabicDigits()} عنصرًا من السجل فقط. لن تتأثر الأحاديث المحفوظة."
                    },
                )
            },
            confirmButton = {
                TextButton(onClick = {
                    if (target == 0) viewModel.clearFavorites() else viewModel.clearHistory()
                    clearBookmarksTarget = null
                }) { Text(stringResource(R.string.hadith_clear_all), color = MaterialTheme.colorScheme.error, fontWeight = FontWeight.Bold) }
            },
            dismissButton = { TextButton(onClick = { clearBookmarksTarget = null }) { Text(stringResource(R.string.hadith_cancel)) } },
        )
    }

    // Delete all confirmation
    if (showDeleteAll) {
        AlertDialog(
            onDismissRequest = { showDeleteAll = false },
            icon = { Icon(Icons.Default.DeleteSweep, null) },
            title = { Text("حذف جميع ملفات الكتب؟") },
            text = { Text("ستحتاج إلى الإنترنت لتنزيل الكتب مرة أخرى. لن تُحذف قائمة الأحاديث المحفوظة.") },
            confirmButton = { TextButton(onClick = { showDeleteAll = false; viewModel.deleteAllBooks() }) { Text("حذف الملفات", color = MaterialTheme.colorScheme.error) } },
            dismissButton = { TextButton(onClick = { showDeleteAll = false }) { Text(stringResource(R.string.hadith_cancel)) } },
        )
    }

    // Delete individual book confirmation
    deleteTargetKey?.let { key ->
        val book = BookCatalog.find(key)
        AlertDialog(
            onDismissRequest = { deleteTargetKey = null },
            icon = { Icon(Icons.Default.Delete, null, tint = MaterialTheme.colorScheme.error) },
            title = { Text("حذف كتاب ${book?.shortTitle.orEmpty()}؟") },
            text = { Text("سيتم حذف بيانات الكتاب من الجهاز. يمكنك إعادة تنزيله لاحقًا. لن تتأثر المحفوظات.") },
            confirmButton = {
                TextButton(
                    onClick = { viewModel.deleteBook(key); deleteTargetKey = null },
                ) { Text(stringResource(R.string.hadith_delete_cd), color = MaterialTheme.colorScheme.error) }
            },
            dismissButton = { TextButton(onClick = { deleteTargetKey = null }) { Text(stringResource(R.string.hadith_cancel)) } },
        )
    }
}

@Composable
private fun SectionTitle(title: String, subtitle: String) {
    Column(Modifier.padding(top = 4.dp, bottom = 2.dp)) {
        Text(title, style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Bold)
        Text(subtitle, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
    }
}

@Composable
private fun HadithSectionTitle(text: String) = SettingsSectionTitle(text)
