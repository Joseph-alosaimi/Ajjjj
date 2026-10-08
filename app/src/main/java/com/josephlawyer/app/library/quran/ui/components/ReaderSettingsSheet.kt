package com.josephlawyer.app.library.quran.ui.components

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Add
import androidx.compose.material.icons.outlined.FormatAlignJustify
import androidx.compose.material.icons.outlined.Remove
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.josephlawyer.app.library.quran.ui.theme.QuranFonts
import com.josephlawyer.app.library.quran.ui.theme.ReaderPalettes

/** حالة إعدادات القراءة الجارية */
data class ReaderSettingsState(
    val fontScale: Float,
    val lineSpacing: Float,
    val paragraphSpacing: Float = 1.0f,
    val fontFamily: String,
    val tashkeel: Boolean,
    val justify: Boolean,
    val readerTheme: String,
    val showMarkers: Boolean,
    val keepScreenOn: Boolean,
    val showTranslation: Boolean,
    val readingMode: String,
)

/**
 * لوحة ضبط سريعة داخل صفحة القراءة:
 * حجم الخط، تباعد الأسطر، تباعد الفقرات، نوع الخط، التشكيل، ضبط النص، ألوان الخلفية، وعلامات المواضع.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ReaderSettingsSheet(
    state: ReaderSettingsState,
    script: String,
    onDismiss: () -> Unit,
    onScript: (String) -> Unit,
    onFontScale: (Float) -> Unit,
    onLineSpacing: (Float) -> Unit,
    onParagraphSpacing: (Float) -> Unit = {},
    onFontFamily: (String) -> Unit,
    onTashkeel: (Boolean) -> Unit,
    onJustify: (Boolean) -> Unit,
    onReaderTheme: (String) -> Unit,
    onShowMarkers: (Boolean) -> Unit,
    onKeepScreenOn: (Boolean) -> Unit,
    onShowTranslation: (Boolean) -> Unit,
    onReadingMode: (String) -> Unit,
) {
    ModalBottomSheet(
        onDismissRequest = onDismiss,
        containerColor = MaterialTheme.colorScheme.surface,
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 20.dp)
                .padding(bottom = 32.dp),
        ) {
            Text("ضبط القراءة", style = MaterialTheme.typography.titleLarge)
            Text(
                "تُطبَّق فورًا وتُحفظ تلقائيًا",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            Spacer(Modifier.height(14.dp))

            // ── وضع العرض ──
            SettingLabel("طريقة العرض (كيف يظهر القرآن على الشاشة)")
            val isImad = state.readingMode == "imad"
            // الخيارات في سطرين: صفحات المصحف/مصحف متواصل، ثم السورة كاملة/آيات في أسطر
            Column(verticalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
                    FilterChip(
                        selected = isImad,
                        onClick = { onReadingMode("imad") },
                        label = { Text("صفحات المصحف", maxLines = 1) },
                    )
                    FilterChip(
                        selected = state.readingMode == "mushaf",
                        onClick = { onReadingMode("mushaf") },
                        label = { Text("مصحف متواصل", maxLines = 1) },
                    )
                }
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
                    FilterChip(
                        selected = state.readingMode == "surah",
                        onClick = { onReadingMode("surah") },
                        label = { Text("السورة كاملة", maxLines = 1) },
                    )
                    FilterChip(
                        selected = state.readingMode == "list",
                        onClick = { onReadingMode("list") },
                        label = { Text("آيات في أسطر", maxLines = 1) },
                    )
                }
            }
            if (isImad) {
                Surface(
                    shape = RoundedCornerShape(14.dp),
                    color = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.45f),
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(top = 8.dp),
                ) {
                    Column(Modifier.padding(horizontal = 14.dp, vertical = 10.dp)) {
                        Text(
                            "رسم وتنسيق القرآن الكريم",
                            style = MaterialTheme.typography.titleSmall,
                            fontWeight = FontWeight.Bold,
                            color = MaterialTheme.colorScheme.primary,
                        )
                        Text(
                            "صفحات مصحف المدينة النبوية (طبعة ١٤٤١هـ) برسمها العثماني وتنسيقها المطبوع تمامًا: ١٥ سطرًا في كل صفحة بخط عثمان طه، " +
                                "مع فواصل الآيات وشارات أسماء السور المزخرفة ورقم الصفحة. الصفحة تملأ الشاشة وتُقلّب بالسحب من اليمين إلى اليسار، " +
                                "واللمس على أي آية يفتح خياراتها. تُنزَّل صور أسطر كل صفحة عند أول عرض لها ثم تُحفظ على الجهاز.",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.padding(top = 4.dp),
                        )
                        Text(
                            "في هذا الوضع يُطبّق لون خلفية القراءة فقط؛ أما الخط وحجمه والتباعد ورسم النص فتبقى كما في المصحف المطبوع.",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.primary.copy(alpha = 0.85f),
                            modifier = Modifier.padding(top = 6.dp),
                        )
                    }
                }
            }

            Spacer(Modifier.height(16.dp))

            // ── رسم النص ──
            SettingLabel("رسم القرآن (كيف تُكتب الآيات)")
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                FilterChip(
                    selected = script != "imlaa",
                    onClick = { onScript("uthmani") },
                    label = { Text("الرسم العثماني") },
                )
                FilterChip(
                    selected = script == "imlaa",
                    onClick = { onScript("imlaa") },
                    label = { Text("الرسم الإملائي") },
                )
            }
            Text(
                "النسخة الإملائية (٦٢٣٦ آية) تُنزَّل مرة واحدة عند أول فتح للقرآن ثم تُحفظ على الجهاز وتعمل دون إنترنت",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.padding(top = 4.dp),
            )

            Spacer(Modifier.height(16.dp))

            // ── حجم الخط ──
            SettingLabel("حجم خط المصحف  ${"%.0f".format(state.fontScale * 100)}٪")
            Row(verticalAlignment = Alignment.CenterVertically) {
                StepperButton(
                    icon = Icons.Outlined.Remove,
                    contentDesc = "تصغير الخط",
                ) { onFontScale((state.fontScale - 0.05f).coerceAtLeast(0.7f)) }
                Slider(
                    value = state.fontScale,
                    onValueChange = onFontScale,
                    valueRange = 0.7f..2.4f,
                    modifier = Modifier.weight(1f).padding(horizontal = 6.dp),
                    colors = SliderDefaults.colors(
                        thumbColor = MaterialTheme.colorScheme.primary,
                        activeTrackColor = MaterialTheme.colorScheme.primary,
                    ),
                )
                StepperButton(
                    icon = Icons.Outlined.Add,
                    contentDesc = "تكبير الخط",
                ) { onFontScale((state.fontScale + 0.05f).coerceAtMost(2.4f)) }
            }
            Text(
                "بِسْمِ ٱللَّهِ ٱلرَّحْمَٰنِ ٱلرَّحِيمِ",
                fontFamily = QuranFonts.familyOf(state.fontFamily),
                fontSize = (18f * state.fontScale).sp,
                textAlign = androidx.compose.ui.text.style.TextAlign.Center,
                modifier = Modifier.fillMaxWidth(),
            )

            Spacer(Modifier.height(16.dp))

            // ── تباعد الأسطر ──
            SettingLabel("المسافة بين الأسطر  ${"%.0f".format(state.lineSpacing * 100)}٪")
            Row(verticalAlignment = Alignment.CenterVertically) {
                StepperButton(
                    icon = Icons.Outlined.Remove,
                    contentDesc = "تقليل التباعد",
                ) { onLineSpacing((state.lineSpacing - 0.1f).coerceAtLeast(0.7f)) }
                Slider(
                    value = state.lineSpacing,
                    onValueChange = onLineSpacing,
                    valueRange = 0.7f..2.2f,
                    modifier = Modifier.weight(1f).padding(horizontal = 6.dp),
                    colors = SliderDefaults.colors(
                        thumbColor = MaterialTheme.colorScheme.primary,
                        activeTrackColor = MaterialTheme.colorScheme.primary,
                    ),
                )
                StepperButton(
                    icon = Icons.Outlined.Add,
                    contentDesc = "زيادة التباعد",
                ) { onLineSpacing((state.lineSpacing + 0.1f).coerceAtMost(2.2f)) }
            }

            Spacer(Modifier.height(16.dp))

            // ── تباعد الفقرات والمقاطع ──
            SettingLabel("المسافة بين الفقرات والمقاطع  ${"%.0f".format(state.paragraphSpacing * 100)}٪")
            Row(verticalAlignment = Alignment.CenterVertically) {
                StepperButton(
                    icon = Icons.Outlined.Remove,
                    contentDesc = "تقليل المسافة بين الفقرات",
                ) { onParagraphSpacing((state.paragraphSpacing - 0.1f).coerceAtLeast(0.5f)) }
                Slider(
                    value = state.paragraphSpacing,
                    onValueChange = onParagraphSpacing,
                    valueRange = 0.5f..2.5f,
                    modifier = Modifier.weight(1f).padding(horizontal = 6.dp),
                    colors = SliderDefaults.colors(
                        thumbColor = MaterialTheme.colorScheme.primary,
                        activeTrackColor = MaterialTheme.colorScheme.primary,
                    ),
                )
                StepperButton(
                    icon = Icons.Outlined.Add,
                    contentDesc = "زيادة المسافة بين الفقرات",
                ) { onParagraphSpacing((state.paragraphSpacing + 0.1f).coerceAtMost(2.5f)) }
            }

            Spacer(Modifier.height(16.dp))

            // ── نوع الخط ──
            SettingLabel("خط المصحف")
            LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
                items(QuranFonts.options.size) { index ->
                    val option = QuranFonts.options[index]
                    FilterChip(
                        selected = state.fontFamily == option.key,
                        onClick = { onFontFamily(option.key) },
                        label = { Text(option.label, maxLines = 1) },
                    )
                }
            }

            Spacer(Modifier.height(16.dp))

            // ── ألوان الخلفية ──
            SettingLabel("لون خلفية القراءة")
            Row(
                horizontalArrangement = Arrangement.spacedBy(10.dp),
                modifier = Modifier.fillMaxWidth(),
            ) {
                ReaderPalettes.options.forEach { palette ->
                    val selected = state.readerTheme == palette.key
                    Column(
                        horizontalAlignment = Alignment.CenterHorizontally,
                        modifier = Modifier.clickable { onReaderTheme(palette.key) },
                    ) {
                        Box(
                            modifier = Modifier
                                .size(44.dp)
                                .clip(CircleShape)
                                .background(palette.background)
                                .border(
                                    width = if (selected) 3.dp else 1.dp,
                                    color = if (selected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.outline,
                                    shape = CircleShape,
                                ),
                            contentAlignment = Alignment.Center,
                        ) {
                            Text("أ", color = palette.ink, fontSize = 18.sp)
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

            Spacer(Modifier.height(16.dp))

            // ── مفاتيح on/off ──
            ToggleRow(
                title = "القراءة بالتشكيل",
                subtitle = "إظهار حركات الضبط كما في المصحف",
                checked = state.tashkeel,
                onChange = onTashkeel,
            )
            ToggleRow(
                title = "ضبط النص من الطرفين",
                subtitle = "تمديد الأسطر لتمام العرض كالمصحف",
                checked = state.justify,
                onChange = onJustify,
                leading = {
                    Icon(
                        Icons.Outlined.FormatAlignJustify,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.primary,
                    )
                },
            )
            ToggleRow(
                title = "علامات المواضع",
                subtitle = "إظهار الصفحات والأجزاء والأحزاب والأرباع داخل النص",
                checked = state.showMarkers,
                onChange = onShowMarkers,
            )
            ToggleRow(
                title = "إبقاء الشاشة مضاءة",
                subtitle = "أثناء القراءة فقط",
                checked = state.keepScreenOn,
                onChange = onKeepScreenOn,
            )
            ToggleRow(
                title = "الترجمة الإنجليزية",
                subtitle = "في وضع قائمة الآيات",
                checked = state.showTranslation,
                onChange = onShowTranslation,
            )
        }
    }
}

@Composable
private fun SettingLabel(text: String) {
    Text(
        text,
        style = MaterialTheme.typography.titleSmall,
        color = MaterialTheme.colorScheme.primary,
        modifier = Modifier.padding(bottom = 6.dp),
    )
}

@Composable
private fun StepperButton(
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    contentDesc: String,
    onClick: () -> Unit,
) {
    Surface(
        onClick = onClick,
        shape = CircleShape,
        color = MaterialTheme.colorScheme.primaryContainer,
        modifier = Modifier.size(38.dp),
    ) {
        Box(contentAlignment = Alignment.Center) {
            Icon(
                icon,
                contentDescription = contentDesc,
                tint = MaterialTheme.colorScheme.primary,
                modifier = Modifier.size(20.dp),
            )
        }
    }
}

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
        shape = RoundedCornerShape(16.dp),
        color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.5f),
        modifier = Modifier
            .fillMaxWidth()
            .padding(vertical = 4.dp),
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 14.dp, vertical = 10.dp),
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
            Switch(checked = checked, onCheckedChange = onChange)
        }
    }
}
