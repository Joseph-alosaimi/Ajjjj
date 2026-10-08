/*
 * صفحة «حساب المواريث» — جدول ناتج حل المسألة.
 * مبنية على كود الفرائض المرفق (مشروع Zaid / libjfaraid، GPL-3.0) مع التعديلات:
 *  - عرض المبالغ بدون الكسر العشري «.00».
 *  - ترتيب أعمدة: الوارث ثم النصيب/الحالة ثم الأرقام.
 *  - صف تسميات للأعمدة، خط أصغر، أزرار نسخ/مشاركة/حفظ/محفوظات.
 */

package com.josephlawyer.app.tools.inheritance
import com.josephlawyer.app.tools.common.DateToolBookmarksButton
import com.josephlawyer.app.tools.common.DateToolSaveDialog
import com.josephlawyer.app.tools.common.DateToolSavedScreen
import com.josephlawyer.app.tools.common.copyToolText
import com.josephlawyer.app.tools.common.shareToolText
import androidx.compose.foundation.background
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Bookmark
import androidx.compose.material.icons.filled.ContentCopy
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Share
import androidx.compose.material.icons.filled.TableChart
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.foundation.border
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Constraints
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.TextUnit
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.josephlawyer.app.tools.inheritance.data.Madhab
import com.josephlawyer.app.tools.inheritance.data.Masala
import com.josephlawyer.app.tools.inheritance.data.Mirath
import com.josephlawyer.app.tools.inheritance.data.Naw3
import com.josephlawyer.app.core.util.toWesternDigits
import com.josephlawyer.app.tools.inheritance.FaraidForm
import com.josephlawyer.app.tools.inheritance.FaraidViewModel
import java.util.Locale
import kotlin.math.ceil

// ---------------------------------------------------------------------------
// نموذج الجدول
// ---------------------------------------------------------------------------

private enum class CellKind { BODY, HEAD, HEAD_AWL, LABEL, SHIRKA, EMPTY }

private data class TableCell(val text: String, val kind: CellKind = CellKind.BODY)

private data class FaraidTable(
    val headRows: List<List<TableCell>>,
    val bodyRows: List<List<TableCell>>,
)

private val EMPTY_CELL = TableCell("", CellKind.EMPTY)

private fun formatAmount(value: Double): String {
    if (!value.isFinite()) return "0"
    if (value % 1.0 == 0.0) {
        return String.format(Locale.US, "%.0f", value)
    }
    val s = String.format(Locale.US, "%.2f", value)
    return s.trimEnd('0').trimEnd('.')
}

private fun tarikaAmount(tarika: Double): String = formatAmount(tarika)

private fun tarikaCell(m: Mirath, tarika: Double, missah: Int): TableCell {
    val sb = StringBuilder()
    sb.append(formatAmount(m.getNassibFardiSahih() * tarika / missah))
    if (m.nbr > 1) {
        sb.append("(*").append(m.nbr).append(")")
    }
    return TableCell(sb.toString())
}

private fun fardhRadText(m: Mirath): String =
    if (m.isMahjoob()) "--"
    else if (m.rad != 0) "${m.rad}+${m.fardh}"
    else "${m.fardh}"

/** النصيب (وللمحجوب تُذكر حالة الحجب فقط) */
private fun naseebStatusText(m: Mirath, shareText: String? = null): String {
    if (m.isMahjoob()) {
        val base = m.hokom.ifBlank { "حجب" }
        return if (base == "حجب") "محجوب" else "$base · محجوب"
    }
    return (shareText ?: m.hokom).ifBlank { "—" }
}

private fun shirkaSuffix(isShirkaCell: Boolean): String = if (isShirkaCell) " ↓" else ""

/** اختيار بنية الجدول حسب نوع المسألة */
private fun buildResultTable(mas2ala: Masala, tarika: Double): FaraidTable =
    when (mas2ala.getNaw3()) {
        Naw3.NAW3_RAD_3ALA_WAHED -> tableWithRad(mas2ala, tarika)
        Naw3.NAW3_RAD_3ALA_MUTAJANISEEN -> tableWithRadWaTashih(mas2ala, tarika)
        Naw3.NAW3_RAD_3ALA_WAHED_ZAWJIA,
        Naw3.NAW3_RAD_3ALA_MUKHTALIFEEN,
        Naw3.NAW3_RAD_3ALA_MUTAJANISEEN_ZAWJIA -> tableWithRadWaJami3a(mas2ala, tarika)
        Naw3.NAW3_RAD_3ALA_MUKHTALIFEEN_ZAWJIA -> tableWithRadWaJami3aWaZawjia(mas2ala, tarika)
        else -> tableWithNoRad(mas2ala, tarika)
    }

private fun labelRow(vararg labels: String): List<TableCell> =
    labels.map { TableCell(it, CellKind.LABEL) }

private fun tableWithNoRad(mas2ala: Masala, tarika: Double): FaraidTable {
    val mawarith = mas2ala.getMawarith()
    val hissabFardi = mas2ala.isHissabFardi()

    val labels = mutableListOf("الوارث", "النصيب", "أصل المسألة")
    if (hissabFardi) labels += "تصح من"
    if (tarika != 0.0) labels += "التركة"

    val headRows = mutableListOf<MutableList<TableCell>>()
    headRows.add(labelRow(*labels.toTypedArray()).toMutableList())

    if (mas2ala.getAwl() != 0) {
        val awlRow = mutableListOf(EMPTY_CELL, EMPTY_CELL, TableCell(mas2ala.getAwl().toString(), CellKind.HEAD_AWL))
        if (hissabFardi) awlRow.add(EMPTY_CELL)
        if (tarika != 0.0) awlRow.add(EMPTY_CELL)
        headRows.add(awlRow)
        val aslRow = mutableListOf(EMPTY_CELL, EMPTY_CELL, TableCell(mas2ala.getAsl().toString(), CellKind.HEAD))
        if (hissabFardi) aslRow.add(TableCell(mas2ala.getMissah().toString(), CellKind.HEAD))
        if (tarika != 0.0) aslRow.add(TableCell(tarikaAmount(tarika), CellKind.HEAD))
        headRows.add(aslRow)
    } else {
        val aslRow = mutableListOf(EMPTY_CELL, EMPTY_CELL, TableCell(mas2ala.getAsl().toString(), CellKind.HEAD))
        if (hissabFardi) aslRow.add(TableCell(mas2ala.getMissah().toString(), CellKind.HEAD))
        if (tarika != 0.0) aslRow.add(TableCell(tarikaAmount(tarika), CellKind.HEAD))
        headRows.add(aslRow)
    }

    val bodyRows = mutableListOf<List<TableCell>>()
    var jadahCol0First = true
    var jadahCol2First = true
    var waladAlomCol0First = true
    var waladAlomCol2First = true
    var shirkaTa3seebFirst = true

    for (m in mawarith) {
        val row = mutableListOf<TableCell>()

        // العمود 0: اسم الوارث
        row.add(TableCell(m.ism))

        // العمود 1: النصيب + الحالة
        var statusShirka = false
        if (m.isJadah() && m.isShirka()) {
            if (jadahCol0First) { statusShirka = true; jadahCol0First = false }
        } else if ((m.isWaladAlom() && mas2ala.isJinsayAwladAlom()) ||
            (m.isWaladOmAwShakik() && mas2ala.isMushtarika())
        ) {
            if (waladAlomCol0First) { statusShirka = true; waladAlomCol0First = false }
        }
        row.add(TableCell(naseebStatusText(m) + shirkaSuffix(statusShirka && !m.isMahjoob())))

        // العمود 2: أسهم أصل المسألة
        var shareKind = CellKind.EMPTY
        if (m.isJadah() && m.isShirka()) {
            if (jadahCol2First) { shareKind = CellKind.SHIRKA; jadahCol2First = false }
        } else if ((m.isWaladAlom() && mas2ala.isJinsayAwladAlom()) ||
            (m.isWaladOmAwShakik() && mas2ala.isMushtarika())
        ) {
            if (waladAlomCol2First) { shareKind = CellKind.SHIRKA; waladAlomCol2First = false }
        } else if (m.isTa3seeb() && mas2ala.isShirkaTa3seeb()) {
            if (shirkaTa3seebFirst) { shareKind = CellKind.SHIRKA; shirkaTa3seebFirst = false }
        } else {
            shareKind = CellKind.BODY
        }
        row.add(
            if (shareKind == CellKind.EMPTY) EMPTY_CELL
            else TableCell((m.getNassibMojmal() ?: "--") + if (shareKind == CellKind.SHIRKA) " ↓" else "")
        )

        if (hissabFardi) {
            row.add(TableCell(m.nassibFardiSahihToString()))
        }
        if (tarika != 0.0) {
            row.add(tarikaCell(m, tarika, mas2ala.getMissah()))
        }
        bodyRows.add(row)
    }
    return FaraidTable(headRows, bodyRows)
}

private fun tableWithRad(mas2ala: Masala, tarika: Double): FaraidTable {
    val mawarith = mas2ala.getMawarith()
    val labels = mutableListOf("الوارث", "النصيب", "أصل المسألة")
    if (tarika != 0.0) labels += "التركة"

    val headRows = mutableListOf<MutableList<TableCell>>()
    headRows.add(labelRow(*labels.toTypedArray()).toMutableList())
    val valueRow = mutableListOf(EMPTY_CELL, EMPTY_CELL, TableCell(mas2ala.getAsl().toString(), CellKind.HEAD))
    if (tarika != 0.0) valueRow.add(TableCell(tarikaAmount(tarika), CellKind.HEAD))
    headRows.add(valueRow)

    val bodyRows = mutableListOf<List<TableCell>>()
    for (m in mawarith) {
        val row = mutableListOf<TableCell>()
        row.add(TableCell(m.ism))
        row.add(TableCell(naseebStatusText(m)))
        row.add(TableCell(fardhRadText(m)))
        if (tarika != 0.0) {
            row.add(tarikaCell(m, tarika, mas2ala.getMissah()))
        }
        bodyRows.add(row)
    }
    return FaraidTable(headRows, bodyRows)
}

private fun tableWithRadWaTashih(mas2ala: Masala, tarika: Double): FaraidTable {
    val mawarith = mas2ala.getMawarith()
    val hissabFardi = mas2ala.isHissabFardi()

    val labels = mutableListOf("الوارث", "النصيب", "أصل المسألة")
    if (hissabFardi) labels += "تصح من"
    if (tarika != 0.0) labels += "التركة"

    val headRows = mutableListOf<MutableList<TableCell>>()
    headRows.add(labelRow(*labels.toTypedArray()).toMutableList())
    val valueRow = mutableListOf(EMPTY_CELL, EMPTY_CELL, TableCell(mas2ala.getAsl().toString(), CellKind.HEAD))
    if (hissabFardi) valueRow.add(TableCell(mas2ala.getMissah().toString(), CellKind.HEAD))
    if (tarika != 0.0) valueRow.add(TableCell(tarikaAmount(tarika), CellKind.HEAD))
    headRows.add(valueRow)

    val bodyRows = mutableListOf<List<TableCell>>()
    var jadahCol2First = true
    var waladAlomCol2First = true

    for (m in mawarith) {
        val row = mutableListOf<TableCell>()
        row.add(TableCell(m.ism))
        row.add(TableCell(naseebStatusText(m)))

        var shareKind = CellKind.EMPTY
        if (m.isJadah() && m.isShirka()) {
            if (jadahCol2First) { shareKind = CellKind.SHIRKA; jadahCol2First = false }
        } else if ((m.isWaladAlom() && mas2ala.isJinsayAwladAlom()) ||
            (m.isWaladOmAwShakik() && mas2ala.isMushtarika())
        ) {
            if (waladAlomCol2First) { shareKind = CellKind.SHIRKA; waladAlomCol2First = false }
        } else {
            shareKind = CellKind.BODY
        }
        row.add(
            if (shareKind == CellKind.EMPTY) EMPTY_CELL
            else TableCell(fardhRadText(m) + if (shareKind == CellKind.SHIRKA) " ↓" else "")
        )

        if (hissabFardi) {
            row.add(TableCell(m.nassibFardiSahihToString()))
        }
        if (tarika != 0.0) {
            row.add(tarikaCell(m, tarika, mas2ala.getMissah()))
        }
        bodyRows.add(row)
    }
    return FaraidTable(headRows, bodyRows)
}

private fun tableWithRadWaJami3a(mas2ala: Masala, tarika: Double): FaraidTable {
    val mawarith = mas2ala.getMawarith()
    val hissabFardi = mas2ala.isHissabFardi()

    val labels = mutableListOf("الوارث", "النصيب", "أصل المسألة", "الجامعة")
    if (hissabFardi) labels += "تصح من"
    if (tarika != 0.0) labels += "التركة"

    val headRows = mutableListOf<MutableList<TableCell>>()
    headRows.add(labelRow(*labels.toTypedArray()).toMutableList())
    val valueRow = mutableListOf(
        EMPTY_CELL,
        EMPTY_CELL,
        TableCell(mas2ala.getAsl().toString(), CellKind.HEAD),
        TableCell(mas2ala.getAslJami3a().toString(), CellKind.HEAD),
    )
    if (hissabFardi) valueRow.add(TableCell(mas2ala.getMissah().toString(), CellKind.HEAD))
    if (tarika != 0.0) valueRow.add(TableCell(tarikaAmount(tarika), CellKind.HEAD))
    headRows.add(valueRow)

    val bodyRows = mutableListOf<List<TableCell>>()
    var jadahCol2First = true
    var waladAlomCol2First = true

    for (m in mawarith) {
        val row = mutableListOf<TableCell>()
        row.add(TableCell(m.ism))
        row.add(TableCell(naseebStatusText(m)))

        var shareKind = CellKind.EMPTY
        if (m.isJadah() && m.isShirka()) {
            if (jadahCol2First) { shareKind = CellKind.SHIRKA; jadahCol2First = false }
        } else if ((m.isWaladAlom() && mas2ala.isJinsayAwladAlom()) ||
            (m.isWaladOmAwShakik() && mas2ala.isMushtarika())
        ) {
            if (waladAlomCol2First) { shareKind = CellKind.SHIRKA; waladAlomCol2First = false }
        } else {
            shareKind = CellKind.BODY
        }
        if (shareKind == CellKind.EMPTY) {
            row.add(EMPTY_CELL)
            row.add(EMPTY_CELL)
        } else {
            val suffix = if (shareKind == CellKind.SHIRKA) " ↓" else ""
            row.add(TableCell((if (m.isMahjoob()) "--" else "${m.fardh}") + suffix))
            row.add(TableCell((m.getNassibMojmal() ?: "--") + suffix))
        }

        if (hissabFardi) {
            row.add(TableCell(m.nassibFardiSahihToString()))
        }
        if (tarika != 0.0) {
            row.add(tarikaCell(m, tarika, mas2ala.getMissah()))
        }
        bodyRows.add(row)
    }
    return FaraidTable(headRows, bodyRows)
}

private fun tableWithRadWaJami3aWaZawjia(mas2ala: Masala, tarika: Double): FaraidTable {
    val mawarith = mas2ala.getMawarith()
    val hissabFardi = mas2ala.isHissabFardi()

    val labels = mutableListOf("الوارث", "النصيب", "أصل المسألة", "الجامعة")
    if (hissabFardi) labels += "تصح من"
    if (tarika != 0.0) labels += "التركة"

    val headRows = mutableListOf<MutableList<TableCell>>()
    headRows.add(labelRow(*labels.toTypedArray()).toMutableList())
    // ندمج أعمدة الزوجية/الرد ضمن صف القيم المختصر (أصل + جامعة)
    val valueRow = mutableListOf(
        EMPTY_CELL,
        EMPTY_CELL,
        TableCell("${mas2ala.getAsl()}/${mas2ala.getAslZawjia()}/${mas2ala.getAslRad()}", CellKind.HEAD),
        TableCell(mas2ala.getAslJami3a().toString(), CellKind.HEAD),
    )
    if (hissabFardi) valueRow.add(TableCell(mas2ala.getMissah().toString(), CellKind.HEAD))
    if (tarika != 0.0) valueRow.add(TableCell(tarikaAmount(tarika), CellKind.HEAD))
    headRows.add(valueRow)

    val bodyRows = mutableListOf<List<TableCell>>()
    var jadahCol2First = true
    var waladAlomCol2First = true
    var i = 0

    for (m in mawarith) {
        i++
        val row = mutableListOf<TableCell>()
        row.add(TableCell(m.ism))
        row.add(TableCell(naseebStatusText(m)))

        var shareKind = CellKind.EMPTY
        if (m.isJadah() && m.isShirka()) {
            if (jadahCol2First) { shareKind = CellKind.SHIRKA; jadahCol2First = false }
        } else if ((m.isWaladAlom() && mas2ala.isJinsayAwladAlom()) ||
            (m.isWaladOmAwShakik() && mas2ala.isMushtarika())
        ) {
            if (waladAlomCol2First) { shareKind = CellKind.SHIRKA; waladAlomCol2First = false }
        } else {
            shareKind = CellKind.BODY
        }
        if (shareKind == CellKind.EMPTY) {
            row.add(EMPTY_CELL)
            row.add(EMPTY_CELL)
        } else {
            val suffix = if (shareKind == CellKind.SHIRKA) " ↓" else ""
            val fardhTxt = if (m.isMahjoob()) "--" else "${m.fardh}"
            val zawjiaBit = when (i) {
                1 -> "1"
                2 -> {
                    var t = mas2ala.getBaqiZawjia().toString()
                    if (mawarith.size > 2) t += "↓"
                    t
                }
                else -> ""
            }
            val radTxt = if (i == 1) "--" else if (m.rad != 0) "${m.rad}" else "--"
            row.add(TableCell(listOf(fardhTxt, zawjiaBit, radTxt).filter { it.isNotBlank() }.joinToString("/") + suffix))
            row.add(TableCell((m.getNassibMojmal() ?: "--") + suffix))
        }

        if (hissabFardi) {
            row.add(TableCell(m.nassibFardiSahihToString()))
        }
        if (tarika != 0.0) {
            row.add(tarikaCell(m, tarika, mas2ala.getMissah()))
        }
        bodyRows.add(row)
    }
    return FaraidTable(headRows, bodyRows)
}

// ---------------------------------------------------------------------------
// رسم الجدول — خط أوضح، عرض ديناميكي بلا التفاف، وارتفاع موحّد للخلايا
// ---------------------------------------------------------------------------

private val NUMERIC_CELL_SIZE = 12.sp
private val TEXT_CELL_SIZE = 12.sp
private val HEAD_CELL_SIZE = 12.sp
private val LABEL_CELL_SIZE = 11.sp
private val TABLE_ROW_HEIGHT = 44.dp
private val TABLE_H_PAD = 12.dp
/** هامش أمان إضافي يمنع قصّ حواف الحروف/الأرقام تحت خلفية الخلية المجاورة. */
private val TABLE_GLYPH_BLEED = 10.dp
/** حد أدنى ضيق للعمود الفارغ فقط — العرض الفعلي يتبع أطول نص في العمود. */
private val TABLE_COL_MIN = 36.dp
private val TABLE_BORDER = 1.dp

private fun cellFontSize(idx: Int): TextUnit = if (idx >= 2) NUMERIC_CELL_SIZE else TEXT_CELL_SIZE

/**
 * قياس عرض كل عمود من أطول نص مرسوم فعليًا فيه (رأس + جسم) باتجاه RTL،
 * مع هامش أمان كافٍ حتى لا يُحجب أي جزء من الأرقام أو النصوص.
 */
@Composable
private fun rememberColumnWidths(table: FaraidTable): List<Dp> {
    val textMeasurer = rememberTextMeasurer()
    val density = LocalDensity.current
    return remember(table, textMeasurer, density) {
        val colCount = maxOf(
            table.headRows.maxOfOrNull { it.size } ?: 0,
            table.bodyRows.maxOfOrNull { it.size } ?: 0,
        )
        if (colCount == 0) return@remember emptyList()

        fun measurePx(text: String, fontSize: TextUnit, bold: Boolean): Float {
            if (text.isEmpty()) return 0f
            val layout = textMeasurer.measure(
                text = text,
                style = TextStyle(
                    fontSize = fontSize,
                    fontWeight = if (bold) FontWeight.Bold else FontWeight.Normal,
                    textAlign = TextAlign.Center,
                ),
                maxLines = 1,
                softWrap = false,
                overflow = TextOverflow.Visible,
                constraints = Constraints(maxWidth = Constraints.Infinity),
            )
            // نأخذ أقصى امتداد فعلي للحروف (بما فيها البروزات الجانبية).
            var minX = 0f
            var maxX = layout.size.width.toFloat()
            val len = layout.layoutInput.text.length
            if (len > 0) {
                minX = Float.POSITIVE_INFINITY
                maxX = Float.NEGATIVE_INFINITY
                for (i in 0 until len) {
                    val box = layout.getBoundingBox(i)
                    minX = minOf(minX, box.left)
                    maxX = maxOf(maxX, box.right)
                }
                if (!minX.isFinite() || !maxX.isFinite()) {
                    minX = 0f
                    maxX = layout.size.width.toFloat()
                }
            }
            return (maxX - minX).coerceAtLeast(layout.size.width.toFloat())
        }

        val padPx = with(density) { (TABLE_H_PAD * 2 + TABLE_GLYPH_BLEED * 2 + TABLE_BORDER * 2).toPx() }
        val minPx = with(density) { TABLE_COL_MIN.toPx() }

        (0 until colCount).map { idx ->
            var maxContentPx = 0f
            table.headRows.forEach { row ->
                if (idx >= row.size) return@forEach
                val cell = row[idx]
                if (cell.text.isEmpty()) return@forEach
                val size = when (cell.kind) {
                    CellKind.LABEL -> LABEL_CELL_SIZE
                    else -> HEAD_CELL_SIZE
                }
                maxContentPx = maxOf(maxContentPx, measurePx(cell.text, size, bold = true))
            }
            table.bodyRows.forEach { row ->
                if (idx >= row.size) return@forEach
                val cell = row[idx]
                if (cell.text.isEmpty()) return@forEach
                maxContentPx = maxOf(
                    maxContentPx,
                    measurePx(cell.text, cellFontSize(idx), bold = false),
                )
            }
            val totalPx = maxOf(minPx, maxContentPx + padPx)
            with(density) { ceil(totalPx.toDouble()).toFloat().toDp() }
        }
    }
}

@Composable
private fun ResultTable(table: FaraidTable, modifier: Modifier = Modifier) {
    val gridColor = MaterialTheme.colorScheme.outline
    val headBg = MaterialTheme.colorScheme.primary
    val headFg = MaterialTheme.colorScheme.onPrimary
    val awlBg = MaterialTheme.colorScheme.secondary
    val awlFg = MaterialTheme.colorScheme.onSecondary
    val labelBg = MaterialTheme.colorScheme.primaryContainer
    val labelFg = MaterialTheme.colorScheme.onPrimaryContainer
    val bodyBg = MaterialTheme.colorScheme.surface
    val bodyFg = MaterialTheme.colorScheme.onSurface
    val emptyBg = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.45f)
    val colWidths = rememberColumnWidths(table)

    // اتجاه الجدول من اليمين إلى اليسار مع عرض أعمدة محسوب بدقة بلا اقتصاص.
    CompositionLocalProvider(LocalLayoutDirection provides LayoutDirection.Rtl) {
        Column(
            modifier = modifier
                .horizontalScroll(rememberScrollState())
                // لا نستخدم clip على الحاوية حتى لا تُقصّ أطراف الحروف عند الحواف.
                .border(TABLE_BORDER, gridColor, MaterialTheme.shapes.small),
        ) {
            table.headRows.forEach { row ->
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    // لا نسمح بتداخل رسم الخلايا
                ) {
                    row.forEachIndexed { idx, cell ->
                        val width = colWidths.getOrElse(idx) { 64.dp }
                        when (cell.kind) {
                            CellKind.EMPTY -> {
                                Box(
                                    modifier = Modifier
                                        .width(width)
                                        .height(TABLE_ROW_HEIGHT)
                                        .background(Color.Transparent)
                                        .border(TABLE_BORDER, gridColor),
                                )
                            }
                            CellKind.LABEL -> HeadCellBox(cell.text, width, labelBg, labelFg, gridColor, LABEL_CELL_SIZE)
                            CellKind.HEAD_AWL -> HeadCellBox(cell.text, width, awlBg, awlFg, gridColor, HEAD_CELL_SIZE)
                            else -> HeadCellBox(cell.text, width, headBg, headFg, gridColor, HEAD_CELL_SIZE)
                        }
                    }
                }
            }
            table.bodyRows.forEach { row ->
                Row(verticalAlignment = Alignment.CenterVertically) {
                    row.forEachIndexed { idx, cell ->
                        val width = colWidths.getOrElse(idx) { 64.dp }
                        val bg = if (cell.kind == CellKind.EMPTY) emptyBg else bodyBg
                        Box(
                            modifier = Modifier
                                .width(width)
                                .height(TABLE_ROW_HEIGHT)
                                .background(bg)
                                .border(TABLE_BORDER, gridColor)
                                .padding(horizontal = TABLE_H_PAD),
                            contentAlignment = Alignment.Center,
                        ) {
                            Text(
                                text = cell.text.toWesternDigits(),
                                color = bodyFg,
                                fontSize = cellFontSize(idx),
                                fontWeight = FontWeight.Normal,
                                textAlign = TextAlign.Center,
                                maxLines = 1,
                                softWrap = false,
                                // Visible: لا اقتصاص داخل الخلية؛ العرض محسوب ليتسع للنص كاملًا.
                                overflow = TextOverflow.Visible,
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun HeadCellBox(
    text: String,
    width: Dp,
    bg: Color,
    fg: Color,
    gridColor: Color,
    fontSize: TextUnit = HEAD_CELL_SIZE,
) {
    Box(
        modifier = Modifier
            .width(width)
            .height(TABLE_ROW_HEIGHT)
            .background(bg)
            .border(TABLE_BORDER, gridColor)
            .padding(horizontal = TABLE_H_PAD),
        contentAlignment = Alignment.Center,
    ) {
        Text(
            text = text.toWesternDigits(),
            color = fg,
            fontSize = fontSize,
            fontWeight = FontWeight.Bold,
            textAlign = TextAlign.Center,
            maxLines = 1,
            softWrap = false,
            overflow = TextOverflow.Visible,
        )
    }
}

// ---------------------------------------------------------------------------
// نص النتيجة للنسخ/المشاركة/الحفظ
// ---------------------------------------------------------------------------

private fun Madhab.displayName(): String = when (this) {
    Madhab.MALIKI -> "مالكي"
    Madhab.CHAFI3I -> "شافعي"
    Madhab.HANAFI -> "حنفي"
    Madhab.HAMBALI -> "حنبلي"
}

private fun Naw3.displayName(): String = when (this) {
    Naw3.NAW3_3ADIA -> "عادية"
    Naw3.NAW3_3ADILA -> "عادلة"
    Naw3.NAW3_AWL -> "عائلة"
    Naw3.NAW3_ALGHARRAWAYN -> "الغَرّاوين"
    Naw3.NAW3_MUSHTARIKA -> "المشترَكة"
    Naw3.NAW3_RAD_3ALA_WAHED -> "ردّ على وارث واحد"
    Naw3.NAW3_RAD_3ALA_MUTAJANISEEN -> "ردّ على متجانسين"
    Naw3.NAW3_RAD_3ALA_MUKHTALIFEEN -> "ردّ على مختلفين"
    Naw3.NAW3_RAD_3ALA_WAHED_ZAWJIA -> "ردّ على وارث واحد (زوجية)"
    Naw3.NAW3_RAD_3ALA_MUTAJANISEEN_ZAWJIA -> "ردّ على متجانسين (زوجية)"
    Naw3.NAW3_RAD_3ALA_MUKHTALIFEEN_ZAWJIA -> "ردّ على مختلفين (زوجية)"
}

private fun formHeirsSummary(form: FaraidForm): String = buildString {
    fun addBool(label: String, v: Boolean) { if (v) appendLine("- $label") }
    fun addCount(label: String, v: Int) { if (v > 0) appendLine("- $label: $v") }
    addBool("الأب", form.alab)
    addBool("الأم", form.alom)
    addBool("الجد الصحيح(لأب)", form.aljad)
    addBool("الجدة لأب", form.aljadahLiAb)
    addBool("الجدة لأم", form.aljadahLiOm)
    if (!form.male && form.zawj) appendLine("- الزوج")
    addCount("الزوجات", form.azawjat)
    addCount("الأبناء", form.alabna)
    addCount("البنات", form.albanat)
    addCount("أبناء الأبناء", form.abnaAlabna)
    addCount("بنات الأبناء", form.banatAlabna)
    addCount("الإخوة لأم", form.alikhwaLiOm)
    addCount("الأخوات لأم", form.alakhawatLiOm)
    addCount("الإخوة الأشقاء", form.alikhwaAlashika)
    addCount("الأخوات الشقيقات", form.alakhawatAshakikat)
    addCount("الإخوة لأب", form.alikhwaLiAb)
    addCount("الأخوات لأب", form.alakhawatLiAb)
    addCount("أبناء الإخوة الأشقاء", form.abnaAlikhwaAlashika)
    addCount("أبناء الإخوة لأب", form.abnaAlikhwaLiAb)
    addCount("الأعمام الأشقاء", form.ala3mamAlashika)
    addCount("الأعمام لأب", form.ala3mamLiAb)
    addCount("أبناء الأعمام الأشقاء", form.abnaAla3mamAlashika)
    addCount("أبناء الأعمام لأب", form.abnaAla3mamLiAb)
}.trim()

fun buildMirathResultText(form: FaraidForm, mas2ala: Masala): String {
    val tarika = form.tarikaText.toDoubleOrNull() ?: 0.0
    return buildString {
        appendLine("حساب المواريث")
        appendLine("المذهب: ${form.madhab.displayName()}")
        appendLine("جنس المتوفى: ${if (form.male) "ذكر" else "أنثى"}")
        if (tarika != 0.0) appendLine("التركة: ${formatAmount(tarika)}")
        appendLine()
        appendLine("الورثة:")
        appendLine(formHeirsSummary(form).ifBlank { "- (لا يوجد)" })
        appendLine()
        appendLine("نوع المسألة: ${mas2ala.getNaw3().displayName()}")
        appendLine("أصل المسألة: ${mas2ala.getAsl()}")
        if (mas2ala.getAwl() != 0) appendLine("العول إلى: ${mas2ala.getAwl()}")
        if (mas2ala.getAslJami3a() != 0) appendLine("أصل الجامعة: ${mas2ala.getAslJami3a()}")
        appendLine("تصح من: ${mas2ala.getMissah()}")
        appendLine()
        appendLine("جدول القسمة:")
        for (m in mas2ala.getMawarith()) {
            val share = if (m.isMahjoob()) {
                val base = m.hokom.ifBlank { "حجب" }
                if (base == "حجب") "محجوب" else "$base · محجوب"
            } else {
                m.getNassibMojmal() ?: m.hokom
            }
            val amount = if (tarika != 0.0 && mas2ala.getMissah() != 0 && !m.isMahjoob()) {
                " | ${formatAmount(m.getNassibFardiSahih() * tarika / mas2ala.getMissah())}"
            } else ""
            appendLine("- ${m.ism}: $share$amount")
        }
        appendLine()
        appendLine("شرح المسألة:")
        append(mas2ala.getSharh().trim())
    }.trim()
}

// ---------------------------------------------------------------------------
// شاشة النتيجة
// ---------------------------------------------------------------------------

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun MirathOutputScreen(
    viewModel: FaraidViewModel,
    onChange: () -> Unit,
    onRestart: () -> Unit,
    onOpenSaved: () -> Unit = {},
) {
    val context = LocalContext.current
    val mas2ala = viewModel.mas2ala
    val form = viewModel.form
    val tarika = form.tarikaText.toDoubleOrNull() ?: 0.0
    var showSave by remember { mutableStateOf(false) }

    Scaffold(
        topBar = {
            TopAppBar(
                title = {
                    Column {
                        Text("حل المسألة", style = MaterialTheme.typography.titleLarge)
                        Text(
                            "حساب المواريث",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onPrimary.copy(alpha = 0.85f),
                        )
                    }
                },
                navigationIcon = {
                    IconButton(onClick = onChange) {
                        Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "رجوع")
                    }
                },
                actions = {
                    DateToolBookmarksButton(kind = "mirath", onOpenSaved = onOpenSaved)
                },
                colors = TopAppBarDefaults.topAppBarColors(
                    containerColor = MaterialTheme.colorScheme.primary,
                    titleContentColor = MaterialTheme.colorScheme.onPrimary,
                    navigationIconContentColor = MaterialTheme.colorScheme.onPrimary,
                    actionIconContentColor = MaterialTheme.colorScheme.onPrimary,
                ),
            )
        },
    ) { innerPadding ->
        if (mas2ala == null || mas2ala.getMawarith().isEmpty()) {
            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(innerPadding)
                    .padding(32.dp),
                verticalArrangement = Arrangement.Center,
                horizontalAlignment = Alignment.CenterHorizontally,
            ) {
                Icon(
                    Icons.Default.TableChart,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.outline,
                    modifier = Modifier.size(64.dp),
                )
                Spacer(Modifier.height(16.dp))
                Text(
                    "لم يتم إدخال أية ورثة.\nعد إلى صفحة المعطيات وأدخل ورثة المسألة ثم اضغط «حل المسألة».",
                    style = MaterialTheme.typography.bodyLarge,
                    textAlign = TextAlign.Center,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                Spacer(Modifier.height(24.dp))
                Button(onClick = onChange) { Text("تغيير المسألة") }
            }
            return@Scaffold
        }

        val table = buildResultTable(mas2ala, tarika)
        val resultText = remember(form, mas2ala) { buildMirathResultText(form, mas2ala) }

        LazyColumn(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding),
            contentPadding = PaddingValues(16.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp),
        ) {
            item {
                Card(
                    modifier = Modifier.fillMaxWidth(),
                    colors = CardDefaults.cardColors(
                        containerColor = MaterialTheme.colorScheme.primaryContainer,
                    ),
                ) {
                    Column(modifier = Modifier.padding(16.dp)) {
                        Text(
                            "المسألة ${mas2ala.getNaw3().displayName()}",
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.Bold,
                            color = MaterialTheme.colorScheme.onPrimaryContainer,
                        )
                        Spacer(Modifier.height(6.dp))
                        Row(horizontalArrangement = Arrangement.spacedBy(16.dp)) {
                            InfoBit("أصل المسألة", mas2ala.getAsl().toString().toWesternDigits())
                            if (mas2ala.getAwl() != 0) {
                                InfoBit("العول إلى", mas2ala.getAwl().toString().toWesternDigits())
                            }
                            if (mas2ala.getAslJami3a() != 0) {
                                InfoBit("أصل الجامعة", mas2ala.getAslJami3a().toString().toWesternDigits())
                            }
                            InfoBit("تصح من", mas2ala.getMissah().toString().toWesternDigits())
                            if (tarika != 0.0) {
                                InfoBit("التركة", formatAmount(tarika).toWesternDigits())
                            }
                        }
                    }
                }
            }

            item {
                Card(
                    modifier = Modifier.fillMaxWidth(),
                    elevation = CardDefaults.cardElevation(defaultElevation = 1.dp),
                ) {
                    Column(modifier = Modifier.padding(12.dp)) {
                        Text(
                            "جدول القسمة",
                            style = MaterialTheme.typography.titleSmall,
                            fontWeight = FontWeight.Bold,
                            color = MaterialTheme.colorScheme.primary,
                        )
                        Spacer(Modifier.height(10.dp))
                        ResultTable(table)
                    }
                }
            }

            item {
                Card(
                    modifier = Modifier.fillMaxWidth(),
                    elevation = CardDefaults.cardElevation(defaultElevation = 1.dp),
                ) {
                    Column(modifier = Modifier.padding(16.dp)) {
                        Text(
                            "شرح المسألة",
                            style = MaterialTheme.typography.titleSmall,
                            fontWeight = FontWeight.Bold,
                            color = MaterialTheme.colorScheme.primary,
                        )
                        Spacer(Modifier.height(8.dp))
                        Text(
                            mas2ala.getSharh().trim(),
                            style = MaterialTheme.typography.bodyLarge,
                            color = MaterialTheme.colorScheme.onSurface,
                        )
                    }
                }
            }

            item {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    FilledTonalButton(
                        onClick = { copyToolText(context, "حساب المواريث", resultText) },
                        modifier = Modifier.weight(1f),
                        contentPadding = PaddingValues(horizontal = 8.dp, vertical = 10.dp),
                    ) {
                        Icon(Icons.Default.ContentCopy, null, Modifier.size(16.dp))
                        Spacer(Modifier.width(4.dp))
                        Text("نسخ", style = MaterialTheme.typography.labelMedium)
                    }
                    FilledTonalButton(
                        onClick = { shareToolText(context, "حساب المواريث", resultText) },
                        modifier = Modifier.weight(1f),
                        contentPadding = PaddingValues(horizontal = 8.dp, vertical = 10.dp),
                    ) {
                        Icon(Icons.Default.Share, null, Modifier.size(16.dp))
                        Spacer(Modifier.width(4.dp))
                        Text("مشاركة", style = MaterialTheme.typography.labelMedium)
                    }
                    FilledTonalButton(
                        onClick = { showSave = true },
                        modifier = Modifier.weight(1f),
                        contentPadding = PaddingValues(horizontal = 8.dp, vertical = 10.dp),
                    ) {
                        Icon(Icons.Default.Bookmark, null, Modifier.size(16.dp))
                        Spacer(Modifier.width(4.dp))
                        Text("حفظ", style = MaterialTheme.typography.labelMedium)
                    }
                }
            }

            item {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(12.dp),
                ) {
                    OutlinedButton(
                        onClick = onChange,
                        modifier = Modifier.weight(1f),
                    ) { Text("تغيير المسألة") }
                    Button(
                        onClick = onRestart,
                        modifier = Modifier.weight(1f),
                    ) {
                        Icon(
                            Icons.Default.Refresh,
                            contentDescription = null,
                            modifier = Modifier.size(18.dp),
                        )
                        Spacer(Modifier.width(6.dp))
                        Text("مسألة جديدة")
                    }
                }
            }

            item { Spacer(Modifier.height(8.dp)) }
        }
    }

    DateToolSaveDialog(
        visible = showSave,
        example = "مثال: مسألة زوج وأم وجد وأخ",
        body = if (mas2ala != null) buildMirathResultText(form, mas2ala) else "",
        kind = "mirath",
        onDismiss = { showSave = false },
    )
}

@Composable
private fun InfoBit(label: String, value: String) {
    Column {
        Text(
            value,
            style = MaterialTheme.typography.titleLarge,
            fontWeight = FontWeight.Bold,
            color = MaterialTheme.colorScheme.onPrimaryContainer,
        )
        Text(
            label,
            style = MaterialTheme.typography.labelSmall,
            color = MaterialTheme.colorScheme.onPrimaryContainer.copy(alpha = 0.8f),
        )
    }
}
