/**
 * CalendarGridPickers - عناصر مشتركة بين منتقيَي التاريخ الميلادي والهجري:
 *
 * - MonthYearNavigatorHeader: رأس التنقل بين الأشهر والسنوات، بصيغة مجموعتين
 *   منفصلتين، كل مجموعة محاطة بزرَي تنقّل (سابق/تالي) مع سهم قائمة منسدلة:
 *   « ‹  اسم الشهر(رقمه) ▼  ›   |   ‹  السنة ▼  › »
 * - MonthGridPickerDialog: شبكة اختيار الشهر (3 أعمدة × 4 صفوف).
 * - YearGridPickerDialog: شبكة اختيار السنة (3 أعمدة وعدة صفوف قابلة للتمرير).
 */
package com.josephlawyer.app.office.components

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.lazy.grid.rememberLazyGridState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.KeyboardArrowLeft
import androidx.compose.material.icons.filled.KeyboardArrowRight
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import com.josephlawyer.app.core.util.toArabicNumerals

/**
 * رأس التنقل بين الأشهر والسنوات — مجموعتان منفصلتان بجوار بعضهما، كل مجموعة
 * محاطة بزرَي تنقّل. النقر على اسم الشهر أو السنة (مع سهم ▼) يفتح شبكة الاختيار.
 */
@Composable
fun MonthYearNavigatorHeader(
    monthLabel: String,
    yearLabel: String,
    onPrevMonth: () -> Unit,
    onNextMonth: () -> Unit,
    onMonthDropdownClick: () -> Unit,
    onPrevYear: () -> Unit,
    onNextYear: () -> Unit,
    onYearDropdownClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    Row(
        modifier = modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.Center,
    ) {
        // مجموعة الشهر: ‹  اسم الشهر(رقمه) ▼  ›
        NavArrowButton(Icons.Default.KeyboardArrowRight, "الشهر السابق", onPrevMonth)
        TextButton(onClick = onMonthDropdownClick, contentPadding = PaddingValues(horizontal = 6.dp, vertical = 4.dp)) {
            Text(monthLabel, style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold, color = MaterialTheme.colorScheme.primary, maxLines = 1)
            Spacer(Modifier.width(3.dp))
            Text("▼", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.primary)
        }
        NavArrowButton(Icons.Default.KeyboardArrowLeft, "الشهر التالي", onNextMonth)

        Text("|", modifier = Modifier.padding(horizontal = 4.dp), color = MaterialTheme.colorScheme.outlineVariant, style = MaterialTheme.typography.titleMedium)

        // مجموعة السنة: ‹  السنة ▼  ›
        NavArrowButton(Icons.Default.KeyboardArrowRight, "السنة السابقة", onPrevYear)
        TextButton(onClick = onYearDropdownClick, contentPadding = PaddingValues(horizontal = 6.dp, vertical = 4.dp)) {
            Text(yearLabel, style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold, color = MaterialTheme.colorScheme.primary, maxLines = 1)
            Spacer(Modifier.width(3.dp))
            Text("▼", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.primary)
        }
        NavArrowButton(Icons.Default.KeyboardArrowLeft, "السنة التالية", onNextYear)
    }
}

@Composable
private fun NavArrowButton(icon: ImageVector, contentDescription: String, onClick: () -> Unit) {
    IconButton(onClick = onClick, modifier = Modifier.size(28.dp)) {
        Icon(icon, contentDescription = contentDescription, modifier = Modifier.size(18.dp))
    }
}

/**
 * نافذة اختيار الشهر بشكل شبكة اختيار (Grid) مرتبة في 3 أعمدة و4 صفوف (12 شهرًا بالضبط).
 * تُستخدم في منتقيَي التاريخ الميلادي والهجري كليهما.
 */
@Composable
fun MonthGridPickerDialog(
    title: String,
    monthNames: List<String>,
    selectedMonthIndex: Int,
    onMonthSelected: (Int) -> Unit,
    onDismiss: () -> Unit,
) {
    Dialog(onDismissRequest = onDismiss) {
        Surface(
            shape = RoundedCornerShape(20.dp),
            color = MaterialTheme.colorScheme.surface,
            tonalElevation = 6.dp,
        ) {
            Column(
                modifier = Modifier.padding(vertical = 16.dp, horizontal = 12.dp).width(300.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
            ) {
                Text(
                    title,
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.Bold,
                    color = MaterialTheme.colorScheme.primary,
                    modifier = Modifier.padding(bottom = 12.dp),
                )
                // شبكة 3 أعمدة × 4 صفوف
                monthNames.chunked(3).forEachIndexed { rowIndex, rowMonths ->
                    Row(
                        modifier = Modifier.fillMaxWidth().padding(vertical = 3.dp),
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                    ) {
                        rowMonths.forEachIndexed { colIndex, name ->
                            val idx = rowIndex * 3 + colIndex
                            val isSelected = idx == selectedMonthIndex
                            Surface(
                                onClick = { onMonthSelected(idx) },
                                modifier = Modifier.weight(1f).height(48.dp),
                                shape = RoundedCornerShape(12.dp),
                                color = if (isSelected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.4f),
                                contentColor = if (isSelected) MaterialTheme.colorScheme.onPrimary else MaterialTheme.colorScheme.onSurface,
                            ) {
                                Row(
                                    modifier = Modifier.fillMaxWidth().fillMaxHeightCompat(),
                                    horizontalArrangement = Arrangement.Center,
                                    verticalAlignment = Alignment.CenterVertically,
                                ) {
                                    Text(
                                        name,
                                        style = MaterialTheme.typography.bodyMedium,
                                        fontWeight = if (isSelected) FontWeight.Bold else FontWeight.Normal,
                                        textAlign = TextAlign.Center,
                                        maxLines = 1,
                                    )
                                }
                            }
                        }
                    }
                }
                Spacer(Modifier.height(8.dp))
                TextButton(onClick = onDismiss) { Text("إغلاق") }
            }
        }
    }
}

/** يملأ الارتفاع الكامل للسطح الأب (Surface) داخل الخلية. */
private fun Modifier.fillMaxHeightCompat(): Modifier = this.fillMaxHeight()

/**
 * نافذة اختيار السنة بشكل شبكة اختيار (Grid) مرتبة في 3 أعمدة وعدة صفوف قابلة للتمرير،
 * مع تمرير تلقائي إلى السنة الحالية عند الفتح.
 */
@Composable
fun YearGridPickerDialog(
    title: String,
    years: List<Int>,
    currentYear: Int,
    onYearSelected: (Int) -> Unit,
    onDismiss: () -> Unit,
) {
    val gridState = rememberLazyGridState()
    LaunchedEffect(Unit) {
        val index = years.indexOf(currentYear).let { if (it < 0) 0 else it }
        gridState.scrollToItem((index - 3).coerceAtLeast(0))
    }
    Dialog(onDismissRequest = onDismiss) {
        Surface(
            shape = RoundedCornerShape(20.dp),
            color = MaterialTheme.colorScheme.surface,
            tonalElevation = 6.dp,
        ) {
            Column(
                modifier = Modifier.padding(vertical = 16.dp, horizontal = 12.dp).width(300.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
            ) {
                Text(
                    title,
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.Bold,
                    color = MaterialTheme.colorScheme.primary,
                    modifier = Modifier.padding(bottom = 12.dp),
                )
                LazyVerticalGrid(
                    columns = GridCells.Fixed(3),
                    state = gridState,
                    modifier = Modifier.height(300.dp).fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    verticalArrangement = Arrangement.spacedBy(6.dp),
                ) {
                    items(years) { yr ->
                        val isSelected = yr == currentYear
                        Surface(
                            onClick = { onYearSelected(yr) },
                            modifier = Modifier.height(48.dp).fillMaxWidth(),
                            shape = RoundedCornerShape(12.dp),
                            color = if (isSelected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.4f),
                            contentColor = if (isSelected) MaterialTheme.colorScheme.onPrimary else MaterialTheme.colorScheme.onSurface,
                        ) {
                            Row(
                                modifier = Modifier.fillMaxWidth().fillMaxHeightCompat(),
                                horizontalArrangement = Arrangement.Center,
                                verticalAlignment = Alignment.CenterVertically,
                            ) {
                                Text(
                                    yr.toString().toArabicNumerals(),
                                    style = MaterialTheme.typography.bodyMedium,
                                    fontWeight = if (isSelected) FontWeight.Bold else FontWeight.Normal,
                                )
                            }
                        }
                    }
                }
                Spacer(Modifier.height(8.dp))
                TextButton(onClick = onDismiss) { Text("إغلاق") }
            }
        }
    }
}
