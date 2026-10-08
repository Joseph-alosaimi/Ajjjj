package com.josephlawyer.app.library.quran.ui.screens

import android.net.Uri
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.MenuBook
import androidx.compose.material.icons.outlined.Add
import androidx.compose.material.icons.outlined.AutoAwesome
import androidx.compose.material.icons.outlined.Backup
import androidx.compose.material.icons.outlined.Close
import androidx.compose.material.icons.outlined.Delete
import androidx.compose.material.icons.outlined.CloudDownload
import androidx.compose.material.icons.outlined.DarkMode
import androidx.compose.material.icons.outlined.DeleteSweep
import androidx.compose.material.icons.outlined.FileDownload
import androidx.compose.material.icons.outlined.FileUpload
import androidx.compose.material.icons.outlined.FormatAlignJustify
import androidx.compose.material.icons.outlined.Headphones
import androidx.compose.material.icons.outlined.LightMode
import androidx.compose.material.icons.outlined.Palette
import androidx.compose.material.icons.outlined.Person
import androidx.compose.material.icons.outlined.PhoneAndroid
import androidx.compose.material.icons.outlined.Remove
import androidx.compose.material.icons.outlined.Speed
import androidx.compose.material.icons.outlined.Spellcheck
import androidx.compose.material.icons.outlined.Storage
import androidx.compose.material.icons.outlined.TextFields
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.josephlawyer.app.library.quran.data.ArabicText
import com.josephlawyer.app.library.quran.data.MushafLineImages
import com.josephlawyer.app.library.quran.data.QuranDatabase
import com.josephlawyer.app.library.quran.ui.components.ReaderSettingsState
import com.josephlawyer.app.library.quran.ui.theme.QuranFonts
import com.josephlawyer.app.library.quran.ui.theme.ReaderPalettes
import com.josephlawyer.app.core.ui.components.InfoRow

/**
 * شاشة الإعدادات الكاملة: المظهر، خط المصحف والمسافات، ألوان الخلفية،
 * التلاوة وسرعتها، وإدارة البيانات والتخزين.
 */
@OptIn(ExperimentalLayoutApi::class)
@Composable
fun SettingsScreen(
    themeMode: String,
    settings: ReaderSettingsState,
    script: String,
    mushafImagesCachedPages: Int = 0,
    mushafImagesBytes: Long = 0L,
    mushafImagesDownloading: Boolean = false,
    mushafImagesProgress: Float = 0f,
    mushafImagesProgressDone: Int = 0,
    onDownloadMushafImages: () -> Unit = {},
    onCancelMushafImagesDownload: () -> Unit = {},
    onClearMushafImages: () -> Unit = {},
    reciterName: String?,
    reciterRewaya: String?,
    reciterCount: Int,
    dbSizeBytes: Long,
    playbackSpeed: Float,
    bookmarksCount: Int,
    savedPagesCount: Int = 0,
    recitationsCount: Int = 0,
    favRecitersCount: Int = 0,
    audioStorageTitle: String = "ذاكرة الجهاز",
    audioStoragePath: String = "",
    audioDownloadedCount: Int = 0,
    audioTotalBytes: Long = 0L,
    onOpenDownloads: () -> Unit = {},
    onTheme: (String) -> Unit,
    onScript: (String) -> Unit,
    onSettingsChange: (ReaderSettingsState.() -> ReaderSettingsState) -> Unit,
    onPickReciter: () -> Unit,
    onSpeed: (Float) -> Unit,
    onReDownload: () -> Unit,
    onClearSavedPages: () -> Unit = {},
    onClearBookmarks: () -> Unit,
    onClearRecitations: () -> Unit = {},
    onClearFavReciters: () -> Unit = {},
    backupFileName: () -> String = { "quran-bookmarks.json" },
    onExportBookmarks: (Uri) -> Unit = {},
    onImportBookmarks: (Uri) -> Unit = {},
) {
    // حالة محلية لخط المصحف تُحدَّث فورًا عند اختيار المستخدم،
    // وتُزامَن مع القيمة المحفوظة من DataStore عند تغيّرها.
    // هذا يضمن أن شريحة الخط (FilterChip) تظهر محددة فورًا دون انتظار كتابة DataStore.
    var localFontFamily by remember(settings.fontFamily) { mutableStateOf(settings.fontFamily) }
    // 0 = الصفحات، 1 = الآيات، 2 = التلاوات، 3 = القراء
    var clearTarget by remember { mutableStateOf<Int?>(null) }
    var showRedownloadDialog by remember { mutableStateOf(false) }
    var showImportInfo by remember { mutableStateOf(false) }
    var showClearImagesDialog by remember { mutableStateOf(false) }
    var showDownloadImagesDialog by remember { mutableStateOf(false) }

    // اختيار مكان حفظ ملف النسخة الاحتياطية (SAF — لا يحتاج أي أذونات)
    val exportLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.CreateDocument("application/json"),
    ) { uri -> if (uri != null) onExportBookmarks(uri) }

    val importLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenDocument(),
    ) { uri -> if (uri != null) onImportBookmarks(uri) }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(horizontal = 16.dp)
            .padding(bottom = 24.dp),
    ) {
        Text(
            "الإعدادات",
            style = MaterialTheme.typography.headlineSmall,
            modifier = Modifier.padding(vertical = 12.dp),
        )

        // ═══ المظهر ═══
        SectionCard(title = "المظهر", icon = Icons.Outlined.Palette) {
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                FilterChip(
                    selected = themeMode == "light",
                    onClick = { onTheme("light") },
                    label = { Text("فاتح") },
                    leadingIcon = { Icon(Icons.Outlined.LightMode, contentDescription = null, modifier = Modifier.size(18.dp)) },
                )
                FilterChip(
                    selected = themeMode == "dark",
                    onClick = { onTheme("dark") },
                    label = { Text("داكن") },
                    leadingIcon = { Icon(Icons.Outlined.DarkMode, contentDescription = null, modifier = Modifier.size(18.dp)) },
                )
                FilterChip(
                    selected = themeMode == "system",
                    onClick = { onTheme("system") },
                    label = { Text("تلقائي") },
                    leadingIcon = { Icon(Icons.Outlined.PhoneAndroid, contentDescription = null, modifier = Modifier.size(18.dp)) },
                )
            }
        }

        // ═══ عرض المصحف ═══
        SectionCard(title = "عرض المصحف", icon = Icons.Outlined.TextFields) {
            SettingLabel("طريقة العرض (كيف يظهر القرآن على الشاشة)")
            val isImad = settings.readingMode == "imad"
            // الخيارات في سطرين: صفحات المصحف/مصحف متواصل، ثم السورة كاملة/آيات في أسطر
            Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    FilterChip(
                        selected = isImad,
                        onClick = { onSettingsChange { copy(readingMode = "imad") } },
                        label = { Text("صفحات المصحف") },
                    )
                    FilterChip(
                        selected = settings.readingMode == "mushaf",
                        onClick = { onSettingsChange { copy(readingMode = "mushaf") } },
                        label = { Text("مصحف متواصل") },
                    )
                }
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    FilterChip(
                        selected = settings.readingMode == "surah",
                        onClick = { onSettingsChange { copy(readingMode = "surah") } },
                        label = { Text("السورة كاملة") },
                    )
                    FilterChip(
                        selected = settings.readingMode == "list",
                        onClick = { onSettingsChange { copy(readingMode = "list") } },
                        label = { Text("آيات في أسطر") },
                    )
                }
            }
            Text(
                when (settings.readingMode) {
                    "imad" -> "صفحات مصحف المدينة النبوية برسمها وتنسيقها المطبوع تمامًا (١٥ سطرًا، خط عثمان طه، فواصل الآيات وشارات السور المزخرفة). الصفحة تملأ الشاشة وتُقلّب بالسحب من اليمين إلى اليسار. يُطبّق لون الخلفية فقط؛ أما الخط وحجمه فكما في المصحف المطبوع."
                    "mushaf" -> "القرآن كاملًا متصلًا صفحةً صفحة بخط وحجم من اختيارك."
                    "surah" -> "كل سورة بنص متصل مستقل."
                    else -> "كل آية في سطر مستقل مع إمكان إظهار الترجمة."
                },
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.padding(top = 6.dp),
            )

            Spacer(Modifier.height(14.dp))
            SettingLabel("رسم القرآن (كيف تُكتب الآيات)")
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                FilterChip(
                    selected = script != "imlaa",
                    onClick = { onScript("uthmani") },
                    label = { Text("الرسم العثماني") },
                    leadingIcon = { Icon(Icons.AutoMirrored.Outlined.MenuBook, contentDescription = null, modifier = Modifier.size(18.dp)) },
                )
                FilterChip(
                    selected = script == "imlaa",
                    onClick = { onScript("imlaa") },
                    label = { Text("الرسم الإملائي") },
                    leadingIcon = { Icon(Icons.Outlined.Spellcheck, contentDescription = null, modifier = Modifier.size(18.dp)) },
                )
            }
            Text(
                if (script == "imlaa") {
                    "الرسم الإملائي: كتابة الآيات بالإملاء العربي المعتاد بدلًا من الرسم العثماني. تُنزَّل النسخة الإملائية (~١٫٣ م.ب) مرة واحدة عند أول فتح للقرآن ثم تُحفظ على الجهاز وتعمل دون إنترنت."
                } else {
                    "رسم المصحف: النص العثماني كما في المصحف الشريف برواية حفص."
                },
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.padding(top = 6.dp),
            )
            Surface(
                shape = RoundedCornerShape(14.dp),
                color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.5f),
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(top = 8.dp),
            ) {
                Column(
                    Modifier.padding(horizontal = 14.dp, vertical = 10.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                ) {
                    Text(
                        if (script == "imlaa") {
                            "الْحَمْدُ لِلَّهِ رَبِّ الْعَالَمِينَ"
                        } else {
                            "ٱلْحَمْدُ لِلَّهِ رَبِّ ٱلْعَٰلَمِينَ"
                        },
                        fontFamily = QuranFonts.familyOf(localFontFamily),
                        fontSize = (19f * settings.fontScale).sp,
                        textAlign = TextAlign.Center,
                        modifier = Modifier.fillMaxWidth(),
                    )
                    Text(
                        if (script == "imlaa") "مثال: الرسم الإملائي" else "مثال: رسم المصحف العثماني",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
            }

            Spacer(Modifier.height(14.dp))
            SettingLabel("خط المصحف")
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                QuranFonts.options.forEach { option ->
                    FilterChip(
                        selected = localFontFamily == option.key,
                        onClick = {
                            localFontFamily = option.key
                            onSettingsChange { copy(fontFamily = option.key) }
                        },
                        label = { Text(option.label) },
                    )
                }
            }

            Spacer(Modifier.height(14.dp))
            SettingLabel("حجم الخط  ${ArabicText.toEastern(("%.0f".format(settings.fontScale * 100)).toIntOrNull() ?: 100)}٪")
            Row(verticalAlignment = Alignment.CenterVertically) {
                RoundIconButton(Icons.Outlined.Remove, "تصغير") {
                    onSettingsChange { copy(fontScale = (fontScale - 0.05f).coerceAtLeast(0.7f)) }
                }
                Slider(
                    value = settings.fontScale,
                    onValueChange = { onSettingsChange { copy(fontScale = it) } },
                    valueRange = 0.7f..2.4f,
                    modifier = Modifier.weight(1f).padding(horizontal = 8.dp),
                    colors = sliderColors(),
                )
                RoundIconButton(Icons.Outlined.Add, "تكبير") {
                    onSettingsChange { copy(fontScale = (fontScale + 0.05f).coerceAtMost(2.4f)) }
                }
            }
            Text(
                "وَرَتِّلِ ٱلْقُرْآنَ تَرْتِيلًا",
                fontFamily = QuranFonts.familyOf(localFontFamily),
                fontSize = (20f * settings.fontScale).sp,
                textAlign = TextAlign.Center,
                modifier = Modifier.fillMaxWidth(),
            )

            Spacer(Modifier.height(14.dp))
            SettingLabel("تباعد الأسطر  ${ArabicText.toEastern(("%.0f".format(settings.lineSpacing * 100)).toIntOrNull() ?: 100)}٪")
            Row(verticalAlignment = Alignment.CenterVertically) {
                RoundIconButton(Icons.Outlined.Remove, "تقليص") {
                    onSettingsChange { copy(lineSpacing = (lineSpacing - 0.1f).coerceAtLeast(0.7f)) }
                }
                Slider(
                    value = settings.lineSpacing,
                    onValueChange = { onSettingsChange { copy(lineSpacing = it) } },
                    valueRange = 0.7f..2.2f,
                    modifier = Modifier.weight(1f).padding(horizontal = 8.dp),
                    colors = sliderColors(),
                )
                RoundIconButton(Icons.Outlined.Add, "زيادة") {
                    onSettingsChange { copy(lineSpacing = (lineSpacing + 0.1f).coerceAtMost(2.2f)) }
                }
            }

            Spacer(Modifier.height(14.dp))
            SettingLabel("المسافة بين الفقرات والمقاطع  ${ArabicText.toEastern(("%.0f".format(settings.paragraphSpacing * 100)).toIntOrNull() ?: 100)}٪")
            Row(verticalAlignment = Alignment.CenterVertically) {
                RoundIconButton(Icons.Outlined.Remove, "تقليص المسافة بين الفقرات") {
                    onSettingsChange { copy(paragraphSpacing = (paragraphSpacing - 0.1f).coerceAtLeast(0.5f)) }
                }
                Slider(
                    value = settings.paragraphSpacing,
                    onValueChange = { onSettingsChange { copy(paragraphSpacing = it) } },
                    valueRange = 0.5f..2.5f,
                    modifier = Modifier.weight(1f).padding(horizontal = 8.dp),
                    colors = sliderColors(),
                )
                RoundIconButton(Icons.Outlined.Add, "زيادة المسافة بين الفقرات") {
                    onSettingsChange { copy(paragraphSpacing = (paragraphSpacing + 0.1f).coerceAtMost(2.5f)) }
                }
            }

            Spacer(Modifier.height(14.dp))
            SettingLabel("لون خلفية القراءة")
            Row(
                horizontalArrangement = Arrangement.spacedBy(10.dp),
                modifier = Modifier.fillMaxWidth(),
            ) {
                ReaderPalettes.options.forEach { palette ->
                    val selected = settings.readerTheme == palette.key
                    Column(
                        horizontalAlignment = Alignment.CenterHorizontally,
                        modifier = Modifier.clickable { onSettingsChange { copy(readerTheme = palette.key) } },
                    ) {
                        Box(
                            modifier = Modifier
                                .size(42.dp)
                                .clip(CircleShape)
                                .background(palette.background)
                                .border(
                                    width = if (selected) 3.dp else 1.dp,
                                    color = if (selected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.outline,
                                    shape = CircleShape,
                                ),
                            contentAlignment = Alignment.Center,
                        ) {
                            Text("أ", color = palette.ink, fontSize = 17.sp)
                        }
                        Spacer(Modifier.height(4.dp))
                        Text(
                            palette.label,
                            style = MaterialTheme.typography.labelSmall,
                            color = if (selected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                }
            }

            Spacer(Modifier.height(10.dp))
            ToggleRow(
                title = "القراءة بالتشكيل",
                subtitle = "إظهار الحركات والضبط كما في المصحف، أو نص مجرد",
                checked = settings.tashkeel,
                onChange = { onSettingsChange { copy(tashkeel = it) } },
            )
            ToggleRow(
                title = "ضبط النص من الطرفين",
                subtitle = "تمديد الأسطر لتستوي حوافها كصفحات المصحف",
                checked = settings.justify,
                onChange = { onSettingsChange { copy(justify = it) } },
                leading = {
                    Icon(Icons.Outlined.FormatAlignJustify, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
                },
            )
            ToggleRow(
                title = "علامات المواضع",
                subtitle = "إظهار الأجزاء والأحزاب والأرباع والصفحات داخل النص",
                checked = settings.showMarkers,
                onChange = { onSettingsChange { copy(showMarkers = it) } },
            )
            ToggleRow(
                title = "إبقاء الشاشة مضاءة",
                subtitle = "منع إطفاء الشاشة أثناء القراءة",
                checked = settings.keepScreenOn,
                onChange = { onSettingsChange { copy(keepScreenOn = it) } },
            )
            ToggleRow(
                title = "الترجمة الإنجليزية",
                subtitle = "إظهار الترجمة أسفل الآيات في وضع القائمة",
                checked = settings.showTranslation,
                onChange = { onSettingsChange { copy(showTranslation = it) } },
            )
        }

        // ═══ رسم وتنسيق القرآن الكريم (صور الصفحات) ═══
        SectionCard(title = "رسم وتنسيق القرآن الكريم", icon = Icons.Outlined.AutoAwesome) {
            Text(
                "صور أسطر مصحف المدينة (٦٠٤ صفحة × ١٥ سطرًا) تُنزَّل عند أول عرض لكل صفحة ثم تُحفظ على الجهاز نهائيًا. " +
                    "يمكنك تنزيلها جميعًا مرة واحدة (~٧٠ م.ب) للقراءة دون إنترنت.",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            Spacer(Modifier.height(10.dp))
            InfoRow("الصفحات المحفوظة", "${ArabicText.toEastern(mushafImagesCachedPages)} / ${ArabicText.toEastern(MushafLineImages.PAGES)}")
            InfoRow("حجم الصور على الجهاز", MushafLineImages.formatSize(mushafImagesBytes))
            if (mushafImagesDownloading) {
                Spacer(Modifier.height(8.dp))
                LinearProgressIndicator(
                    progress = { mushafImagesProgress },
                    modifier = Modifier.fillMaxWidth(),
                )
                Spacer(Modifier.height(6.dp))
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text(
                        "جاري التنزيل… ${ArabicText.toEastern(mushafImagesProgressDone)} / ${ArabicText.toEastern(MushafLineImages.PAGES)} صفحة",
                        style = MaterialTheme.typography.labelMedium,
                        color = MaterialTheme.colorScheme.primary,
                        modifier = Modifier.weight(1f),
                    )
                    TextButton(onClick = onCancelMushafImagesDownload) {
                        Icon(Icons.Outlined.Close, contentDescription = null, modifier = Modifier.size(16.dp))
                        Spacer(Modifier.width(4.dp))
                        Text("إيقاف")
                    }
                }
            } else {
                Spacer(Modifier.height(10.dp))
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    Button(
                        onClick = { showDownloadImagesDialog = true },
                        enabled = mushafImagesCachedPages < MushafLineImages.PAGES,
                        modifier = Modifier.weight(1f),
                    ) {
                        Icon(Icons.Outlined.CloudDownload, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(Modifier.width(6.dp))
                        Text(if (mushafImagesCachedPages >= MushafLineImages.PAGES) "جميع الصفحات محفوظة" else "تنزيل كل الصفحات")
                    }
                    OutlinedButton(
                        onClick = { showClearImagesDialog = true },
                        enabled = mushafImagesBytes > 0L,
                    ) {
                        Icon(Icons.Outlined.Delete, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(Modifier.width(6.dp))
                        Text("حذف")
                    }
                }
            }
        }

        // ═══ التلاوة ═══
        SectionCard(title = "التلاوة", icon = Icons.Outlined.Headphones) {
            Surface(
                onClick = onPickReciter,
                shape = RoundedCornerShape(14.dp),
                color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.5f),
                modifier = Modifier.fillMaxWidth(),
            ) {
                Row(
                    modifier = Modifier.padding(14.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Icon(Icons.Outlined.Person, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
                    Spacer(Modifier.width(10.dp))
                    Column(Modifier.weight(1f)) {
                        Text(reciterName ?: "اختر قارئًا", style = MaterialTheme.typography.titleMedium)
                        Text(
                            reciterRewaya ?: "${ArabicText.toEastern(reciterCount)} قارئًا متاحًا",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                    TextButton(onClick = onPickReciter) { Text("تغيير") }
                }
            }

            Spacer(Modifier.height(12.dp))
            Row(verticalAlignment = Alignment.CenterVertically) {
                Icon(Icons.Outlined.Speed, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
                Spacer(Modifier.width(10.dp))
                SettingLabel("سرعة التلاوة  ${"%.2f".format(playbackSpeed)}×")
            }
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                listOf(0.75f, 1.0f, 1.25f, 1.5f).forEach { s ->
                    FilterChip(
                        selected = kotlin.math.abs(playbackSpeed - s) < 0.01f,
                        onClick = { onSpeed(s) },
                        label = { Text("${"%.2f".format(s)}×") },
                    )
                }
            }
        }

        // ═══ تلاوات محفوظة دون إنترنت ═══
        SectionCard(title = "التلاوات المحفوظة", icon = Icons.Outlined.CloudDownload) {
            InfoRow("مكان الحفظ", audioStorageTitle)
            if (audioStoragePath.isNotBlank()) {
                Text(
                    audioStoragePath,
                    style = MaterialTheme.typography.labelSmall,
                    fontSize = 10.sp,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.padding(bottom = 4.dp),
                )
            }
            InfoRow("السور المنزّلة", "${ArabicText.toEastern(audioDownloadedCount)} ملف")
            InfoRow("المساحة المستخدمة", QuranDatabase.formatSize(audioTotalBytes))
            Spacer(Modifier.height(10.dp))
            OutlinedButton(
                onClick = onOpenDownloads,
                modifier = Modifier.fillMaxWidth(),
            ) {
                Icon(Icons.Outlined.Storage, contentDescription = null, modifier = Modifier.size(18.dp))
                Spacer(Modifier.width(6.dp))
                Text("إدارة التنزيلات ومكان الحفظ")
            }
        }

        // ═══ نسخة احتياطية من المحفوظات ═══
        SectionCard(title = "نسخة احتياطية للمحفوظات", icon = Icons.Outlined.Backup) {
            Text(
                "احفظ جميع محفوظاتك (الصفحات، الآيات وملاحظاتها، التلاوات، القراء) في ملف JSON واحد، واستعدها في أي وقت أو على جهاز آخر.",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            Spacer(Modifier.height(12.dp))
            Button(
                onClick = { exportLauncher.launch(backupFileName()) },
                modifier = Modifier.fillMaxWidth(),
            ) {
                Icon(Icons.Outlined.FileUpload, contentDescription = null, modifier = Modifier.size(18.dp))
                Spacer(Modifier.width(6.dp))
                Text("تصدير المحفوظات (JSON)")
            }
            Spacer(Modifier.height(8.dp))
            OutlinedButton(
                onClick = {
                    importLauncher.launch(arrayOf("application/json", "text/plain", "text/json", "*/*"))
                },
                modifier = Modifier.fillMaxWidth(),
            ) {
                Icon(Icons.Outlined.FileDownload, contentDescription = null, modifier = Modifier.size(18.dp))
                Spacer(Modifier.width(6.dp))
                Text("استيراد المحفوظات من ملف JSON")
            }
            Spacer(Modifier.height(8.dp))
            TextButton(onClick = { showImportInfo = true }, modifier = Modifier.fillMaxWidth()) {
                Text("كيف يعمل الاستيراد؟", style = MaterialTheme.typography.labelMedium)
            }
        }

        // ═══ إدارة المحفوظات (مسح مستقل لكل قائمة) ═══
        SectionCard(title = "إدارة المحفوظات", icon = Icons.Outlined.DeleteSweep) {
            Text(
                "كل زر هنا يمسح قائمته وحدها ولا يؤثر على بقية القوائم.",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            Spacer(Modifier.height(10.dp))
            Row(horizontalArrangement = Arrangement.spacedBy(10.dp), modifier = Modifier.fillMaxWidth()) {
                OutlinedButton(
                    onClick = { clearTarget = 0 },
                    enabled = savedPagesCount > 0,
                    modifier = Modifier.weight(1f),
                ) {
                    Icon(Icons.Outlined.DeleteSweep, contentDescription = null, modifier = Modifier.size(16.dp))
                    Spacer(Modifier.width(4.dp))
                    Text("الصفحات (${ArabicText.toEastern(savedPagesCount)})", maxLines = 1)
                }
                OutlinedButton(
                    onClick = { clearTarget = 1 },
                    enabled = bookmarksCount > 0,
                    modifier = Modifier.weight(1f),
                ) {
                    Icon(Icons.Outlined.DeleteSweep, contentDescription = null, modifier = Modifier.size(16.dp))
                    Spacer(Modifier.width(4.dp))
                    Text("الآيات (${ArabicText.toEastern(bookmarksCount)})", maxLines = 1)
                }
            }
            Spacer(Modifier.height(8.dp))
            Row(horizontalArrangement = Arrangement.spacedBy(10.dp), modifier = Modifier.fillMaxWidth()) {
                OutlinedButton(
                    onClick = { clearTarget = 2 },
                    enabled = recitationsCount > 0,
                    modifier = Modifier.weight(1f),
                ) {
                    Icon(Icons.Outlined.DeleteSweep, contentDescription = null, modifier = Modifier.size(16.dp))
                    Spacer(Modifier.width(4.dp))
                    Text("التلاوات (${ArabicText.toEastern(recitationsCount)})", maxLines = 1)
                }
                OutlinedButton(
                    onClick = { clearTarget = 3 },
                    enabled = favRecitersCount > 0,
                    modifier = Modifier.weight(1f),
                ) {
                    Icon(Icons.Outlined.DeleteSweep, contentDescription = null, modifier = Modifier.size(16.dp))
                    Spacer(Modifier.width(4.dp))
                    Text("القراء (${ArabicText.toEastern(favRecitersCount)})", maxLines = 1)
                }
            }
        }

        // ═══ البيانات والتخزين ═══
        SectionCard(title = "البيانات والتخزين", icon = Icons.Outlined.Storage) {
            InfoRow("حجم قاعدة البيانات", QuranDatabase.formatSize(dbSizeBytes))
            InfoRow("عدد الآيات المحفوظة", "٦٢٣٦ آية في ${ArabicText.toEastern(604)} صفحة")
            InfoRow("آيات المفضلة", ArabicText.toEastern(bookmarksCount))

            Spacer(Modifier.height(10.dp))
            HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
            Spacer(Modifier.height(10.dp))

            Text(
                "المصحف يُنزَّل مرة واحدة عند أول تشغيل (~٢٫٦ م.ب) ثم يعمل دون إنترنت.",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            Spacer(Modifier.height(10.dp))
            OutlinedButton(
                onClick = { showRedownloadDialog = true },
                modifier = Modifier.fillMaxWidth(),
            ) {
                Icon(Icons.Outlined.CloudDownload, contentDescription = null, modifier = Modifier.size(18.dp))
                Spacer(Modifier.width(6.dp))
                Text("إعادة تنزيل المصحف")
            }
        }

        Spacer(Modifier.height(8.dp))
        Text(
            "القرآن الكريم — مصحف رقمي كامل\nالتلاوات من mp3quran.net",
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            textAlign = TextAlign.Center,
            modifier = Modifier.fillMaxWidth(),
        )
    }

    clearTarget?.let { target ->
        val title = when (target) {
            0 -> "مسح كل الصفحات المحفوظة؟"
            1 -> "مسح كل الآيات المحفوظة؟"
            2 -> "مسح كل التلاوات المفضّلة؟"
            else -> "مسح كل القراء المفضّلين؟"
        }
        val body = when (target) {
            0 -> "سيتم مسح ${ArabicText.toEastern(savedPagesCount)} صفحة محفوظة فقط. لن تتأثر الآيات ولا التلاوات ولا القراء."
            1 -> "سيتم مسح ${ArabicText.toEastern(bookmarksCount)} آية محفوظة مع ملاحظاتها فقط. لن تتأثر الصفحات ولا التلاوات ولا القراء."
            2 -> "سيتم مسح ${ArabicText.toEastern(recitationsCount)} تلاوة مفضّلة فقط. لن يُحذف أي ملف صوتي منزّل."
            else -> "سيتم مسح ${ArabicText.toEastern(favRecitersCount)} قارئ من المفضلة فقط. لن تتأثر بقية المحفوظات."
        }
        AlertDialog(
            onDismissRequest = { clearTarget = null },
            icon = { Icon(Icons.Outlined.DeleteSweep, contentDescription = null, tint = MaterialTheme.colorScheme.error) },
            title = { Text(title) },
            text = { Text(body) },
            confirmButton = {
                TextButton(onClick = {
                    when (target) {
                        0 -> onClearSavedPages()
                        1 -> onClearBookmarks()
                        2 -> onClearRecitations()
                        else -> onClearFavReciters()
                    }
                    clearTarget = null
                }) { Text("مسح", color = MaterialTheme.colorScheme.error, fontWeight = FontWeight.Bold) }
            },
            dismissButton = { TextButton(onClick = { clearTarget = null }) { Text("إلغاء") } },
        )
    }
    if (showImportInfo) {
        AlertDialog(
            onDismissRequest = { showImportInfo = false },
            icon = { Icon(Icons.Outlined.Backup, contentDescription = null) },
            title = { Text("عن الاستيراد والتصدير") },
            text = {
                Text(
                    "• التصدير يكتب ملف JSON يحوي جميع المحفوظات مع ملاحظاتها وتواريخها.\n" +
                        "• الاستيراد يتحقق من صحة الملف أولًا، ثم يدمج العناصر الجديدة مع محفوظاتك الحالية.\n" +
                        "• لا يُحذف أي عنصر موجود، والعناصر المكرّرة تُتجاهل فلا يحدث تكرار.",
                )
            },
            confirmButton = { TextButton(onClick = { showImportInfo = false }) { Text("حسنًا") } },
        )
    }
    if (showDownloadImagesDialog) {
        AlertDialog(
            onDismissRequest = { showDownloadImagesDialog = false },
            icon = { Icon(Icons.Outlined.CloudDownload, contentDescription = null) },
            title = { Text("تنزيل صفحات المصحف بالصور؟") },
            text = {
                Text(
                    "سيُنزَّل ما تبقى من صفحات وضع «رسم وتنسيق القرآن الكريم» " +
                        "(${ArabicText.toEastern(MushafLineImages.PAGES - mushafImagesCachedPages)} صفحة، نحو ٧٠ م.ب للمصحف كاملًا). " +
                        "يُفضّل الاتصال بشبكة Wi-Fi. يمكنك إيقاف التنزيل في أي وقت واستكماله لاحقًا.",
                )
            },
            confirmButton = {
                TextButton(onClick = {
                    showDownloadImagesDialog = false
                    onDownloadMushafImages()
                }) { Text("تنزيل الآن") }
            },
            dismissButton = { TextButton(onClick = { showDownloadImagesDialog = false }) { Text("إلغاء") } },
        )
    }
    if (showClearImagesDialog) {
        AlertDialog(
            onDismissRequest = { showClearImagesDialog = false },
            icon = { Icon(Icons.Outlined.Delete, contentDescription = null, tint = MaterialTheme.colorScheme.error) },
            title = { Text("حذف صور صفحات المصحف؟") },
            text = {
                Text(
                    "سيتم حذف ${ArabicText.toEastern(mushafImagesCachedPages)} صفحة (${MushafLineImages.formatSize(mushafImagesBytes)}) من الجهاز. " +
                        "ستُنزَّل الصور مرة أخرى عند عرض الصفحات في وضع «رسم وتنسيق القرآن الكريم». لا تتأثر المحفوظات ولا التلاوات.",
                )
            },
            confirmButton = {
                TextButton(onClick = {
                    showClearImagesDialog = false
                    onClearMushafImages()
                }) { Text("حذف", color = MaterialTheme.colorScheme.error, fontWeight = FontWeight.Bold) }
            },
            dismissButton = { TextButton(onClick = { showClearImagesDialog = false }) { Text("إلغاء") } },
        )
    }
    if (showRedownloadDialog) {
        AlertDialog(
            onDismissRequest = { showRedownloadDialog = false },
            title = { Text("إعادة تنزيل المصحف؟") },
            text = { Text("سيتم حذف النسخة المحلية وتنزيل قاعدة البيانات من جديد (~٢٫٦ م.ب). يحتاج اتصال إنترنت.") },
            confirmButton = {
                TextButton(onClick = {
                    showRedownloadDialog = false
                    onReDownload()
                }) { Text("تنزيل الآن") }
            },
            dismissButton = { TextButton(onClick = { showRedownloadDialog = false }) { Text("إلغاء") } },
        )
    }
}

@Composable
private fun SectionCard(
    title: String,
    icon: ImageVector,
    content: @Composable () -> Unit,
) {
    Surface(
        shape = RoundedCornerShape(20.dp),
        color = MaterialTheme.colorScheme.surface,
        tonalElevation = 1.dp,
        border = androidx.compose.foundation.BorderStroke(
            1.dp,
            Brush.verticalGradient(
                listOf(
                    MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.5f),
                    MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.15f),
                ),
            ),
        ),
        modifier = Modifier
            .fillMaxWidth()
            .padding(vertical = 8.dp),
    ) {
        Column(Modifier.padding(16.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Icon(icon, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
                Spacer(Modifier.width(8.dp))
                Text(
                    title,
                    style = MaterialTheme.typography.titleMedium,
                    color = MaterialTheme.colorScheme.primary,
                    fontWeight = FontWeight.Bold,
                )
            }
            Spacer(Modifier.height(12.dp))
            content()
        }
    }
}

@Composable
private fun SettingLabel(text: String) {
    Text(
        text,
        style = MaterialTheme.typography.titleSmall,
        modifier = Modifier.padding(bottom = 6.dp),
    )
}

@Composable
private fun RoundIconButton(icon: ImageVector, contentDesc: String, onClick: () -> Unit) {
    Surface(
        onClick = onClick,
        shape = CircleShape,
        color = MaterialTheme.colorScheme.primaryContainer,
        modifier = Modifier.size(36.dp),
    ) {
        Box(contentAlignment = Alignment.Center) {
            Icon(icon, contentDescription = contentDesc, tint = MaterialTheme.colorScheme.primary, modifier = Modifier.size(18.dp))
        }
    }
}

@Composable
private fun sliderColors() = SliderDefaults.colors(
    thumbColor = MaterialTheme.colorScheme.primary,
    activeTrackColor = MaterialTheme.colorScheme.primary,
    inactiveTrackColor = MaterialTheme.colorScheme.primary.copy(alpha = 0.2f),
)

@Composable
private fun ToggleRow(
    title: String,
    subtitle: String,
    checked: Boolean,
    onChange: (Boolean) -> Unit,
    leading: (@Composable () -> Unit)? = null,
) {
    Surface(
        onClick = { onChange(!checked) },
        shape = RoundedCornerShape(14.dp),
        color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.5f),
        modifier = Modifier
            .fillMaxWidth()
            .padding(vertical = 4.dp),
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 14.dp, vertical = 8.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            leading?.invoke()
            Spacer(Modifier.width(10.dp))
            Column(Modifier.weight(1f)) {
                Text(title, style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Medium)
                Text(
                    subtitle,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
            // Surface هو نقطة النقر الوحيدة؛ يمنع تبديلًا مزدوجًا من Switch ثم Surface.
            Switch(checked = checked, onCheckedChange = null)
        }
    }
}

@Composable
private fun InfoRow(label: String, value: String) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(vertical = 4.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text(label, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
        Spacer(Modifier.weight(1f))
        Text(value, style = MaterialTheme.typography.bodyMedium, fontWeight = FontWeight.Bold)
    }
}
