package com.josephlawyer.app.library.quran.ui.components

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.ui.geometry.Size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.josephlawyer.app.library.quran.data.ArabicText
import com.josephlawyer.app.library.quran.ui.theme.AmiriFont
import com.josephlawyer.app.library.quran.ui.theme.Gold
import com.josephlawyer.app.library.quran.ui.theme.SajdaRed
import kotlin.math.cos
import kotlin.math.min
import kotlin.math.sin

@Composable
fun OctagonAyahBadge(
    number: Int,
    modifier: Modifier = Modifier,
    size: Dp = 30.dp,
    fill: Color = Color.Transparent,
    stroke: Color = Gold,
) {
    Box(modifier = modifier.size(size), contentAlignment = Alignment.Center) {
        Canvas(modifier = Modifier.fillMaxSize()) {
            val path = octagonPath(this.size.width, this.size.height)
            if (fill != Color.Transparent) drawPath(path, fill)
            drawPath(path, stroke, style = Stroke(width = 1.6.dp.toPx()))
        }
        Text(
            text = ArabicText.toEastern(number),
            fontFamily = AmiriFont,
            fontSize = (size.value * 0.38f).sp,
            color = stroke,
            fontWeight = FontWeight.Bold,
        )
    }
}

@Composable
fun CircleAyahBadge(
    number: Int,
    modifier: Modifier = Modifier,
    size: Dp = 28.dp,
    fill: Color = Gold.copy(alpha = 0.15f),
    stroke: Color = Gold,
    textColor: Color = Gold,
) {
    Box(
        modifier = modifier
            .size(size)
            .clip(CircleShape)
            .background(fill)
            .border(1.dp, stroke, CircleShape),
        contentAlignment = Alignment.Center,
    ) {
        Text(
            text = ArabicText.toEastern(number),
            fontFamily = AmiriFont,
            fontSize = (size.value * 0.4f).sp,
            color = textColor,
            fontWeight = FontWeight.Bold,
        )
    }
}

@Composable
fun SajdaChip(modifier: Modifier = Modifier) {
    Box(
        modifier = modifier
            .clip(CircleShape)
            .background(SajdaRed.copy(alpha = 0.12f))
            .border(1.dp, SajdaRed.copy(alpha = 0.55f), CircleShape)
            .padding(horizontal = 8.dp, vertical = 2.dp),
        contentAlignment = Alignment.Center,
    ) {
        Text(
            text = "سجدة",
            color = SajdaRed,
            fontSize = 11.sp,
            fontWeight = FontWeight.Bold,
        )
    }
}

@Composable
fun GeometricFrame(
    modifier: Modifier = Modifier,
    content: @Composable BoxScope.() -> Unit,
) {
    val gold = Gold
    val emerald = MaterialTheme.colorScheme.primary
    Box(modifier = modifier) {
        Canvas(modifier = Modifier.fillMaxSize()) {
            val w = size.width
            val h = size.height
            val m = 8.dp.toPx()
            val stroke = Stroke(width = 1.4.dp.toPx())
            drawRect(gold.copy(alpha = 0.55f), topLeft = Offset(m, m), size = Size(w - 2 * m, h - 2 * m), style = stroke)
            drawRect(emerald.copy(alpha = 0.35f), topLeft = Offset(m + 4.dp.toPx(), m + 4.dp.toPx()), size = Size(w - 2 * m - 8.dp.toPx(), h - 2 * m - 8.dp.toPx()), style = Stroke(width = 1.dp.toPx()))
            val c = 10.dp.toPx()
            listOf(
                Offset(m, m), Offset(w - m, m), Offset(m, h - m), Offset(w - m, h - m),
            ).forEach { o ->
                drawCircle(gold, radius = 2.4.dp.toPx(), center = o)
            }
            val arm = 14.dp.toPx()
            val corners = listOf(
                Offset(m, m) to listOf(Offset(arm, 0f), Offset(0f, arm)),
                Offset(w - m, m) to listOf(Offset(-arm, 0f), Offset(0f, arm)),
                Offset(m, h - m) to listOf(Offset(arm, 0f), Offset(0f, -arm)),
                Offset(w - m, h - m) to listOf(Offset(-arm, 0f), Offset(0f, -arm)),
            )
            corners.forEach { (origin, dirs) ->
                dirs.forEach { d ->
                    drawLine(gold, origin, origin + d, strokeWidth = 2.dp.toPx())
                }
            }
        }
        Box(modifier = Modifier.padding(16.dp), content = content)
    }
}

@Composable
fun StarBurst(modifier: Modifier = Modifier, color: Color = Gold.copy(alpha = 0.35f)) {
    Canvas(modifier = modifier) {
        val cx = size.width / 2f
        val cy = size.height / 2f
        val r = min(size.width, size.height) / 2f
        val path = Path()
        val points = 8
        for (i in 0 until points * 2) {
            val angle = Math.toRadians(-90.0 + i * 360.0 / (points * 2))
            val radius = if (i % 2 == 0) r else r * 0.45f
            val x = cx + (cos(angle) * radius).toFloat()
            val y = cy + (sin(angle) * radius).toFloat()
            if (i == 0) path.moveTo(x, y) else path.lineTo(x, y)
        }
        path.close()
        drawPath(path, color)
    }
}

private fun octagonPath(w: Float, h: Float): Path {
    val m = min(w, h)
    val inset = m * 0.22f
    val l = (w - m) / 2f
    val t = (h - m) / 2f
    return Path().apply {
        moveTo(l + inset, t)
        lineTo(l + m - inset, t)
        lineTo(l + m, t + inset)
        lineTo(l + m, t + m - inset)
        lineTo(l + m - inset, t + m)
        lineTo(l + inset, t + m)
        lineTo(l, t + m - inset)
        lineTo(l, t + inset)
        close()
    }
}

// ───────────────── فاصل صفحات المصحف الزخرفي ─────────────────

/** ألوان فاصل المصحف الثابتة: عاجي/كريمي بإطار ذهبي وزخارف خضراء داكنة. */
private val SepIvory = Color(0xFFFBF5E4)
private val SepIvoryDeep = Color(0xFFF3E9CF)
private val SepGreen = Color(0xFF1B5E4B)
private val SepGreenDeep = Color(0xFF123E32)
private val SepGold = Color(0xFFB08D2E)
private val SepGoldBright = Color(0xFFD4AF37)

/**
 * فاصل زخرفي فاخر بين صفحات القرآن الكريم — معاد للاستخدام لكل صفحة.
 *
 * شريط أفقي منخفض الارتفاع، متناظر الجانبين، بخلفية عاجية وإطار ذهبي رفيع،
 * مع زخارف إسلامية (أخضر داكن وذهبي) على الطرفين، وخمسة أقسام متناسقة:
 * اسم السورة | الجزء | الحزب | الربع | رقم الصفحة.
 * تُمرَّر البيانات لكل صفحة فتتغيّر تلقائيًا، ويدعم RTL ومختلف أحجام الشاشات.
 */
@Composable
fun MushafPageSeparator(
    surahName: String,
    juz: Int,
    hizb: Int,
    quarter: Int,
    page: Int,
    modifier: Modifier = Modifier,
) {
    Box(
        modifier = modifier
            .fillMaxWidth()
            .padding(vertical = 6.dp)
            .clip(RoundedCornerShape(12.dp))
            .background(SepIvory)
            .border(1.dp, SepGold.copy(alpha = 0.9f), RoundedCornerShape(12.dp)),
    ) {
        // إطار داخلي شعري ثانٍ يلمع كزخرفة المصحف
        Canvas(modifier = Modifier.matchParentSize()) {
            val m = 3.dp.toPx()
            drawRect(
                color = SepGoldBright.copy(alpha = 0.35f),
                topLeft = Offset(m, m),
                size = Size(size.width - 2 * m, size.height - 2 * m),
                style = Stroke(width = 0.8.dp.toPx()),
            )
        }
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 6.dp, vertical = 5.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            SepEndOrnament(Modifier.size(width = 22.dp, height = 44.dp))
            Spacer(Modifier.size(4.dp))

            // قسم السورة — الأبرز والأكبر (لوحة عنوان + اسم داخل إطار ذهبي مرن)
            Column(
                modifier = Modifier.weight(1f),
                horizontalAlignment = Alignment.CenterHorizontally,
            ) {
                SepTitlePlate("سورة")
                Spacer(Modifier.size(2.dp))
                Box(
                    modifier = Modifier
                        .clip(RoundedCornerShape(8.dp))
                        .background(SepGold.copy(alpha = 0.10f))
                        .border(1.dp, SepGold.copy(alpha = 0.75f), RoundedCornerShape(8.dp))
                        .padding(horizontal = 8.dp, vertical = 2.dp),
                    contentAlignment = Alignment.Center,
                ) {
                    Text(
                        text = surahName,
                        fontFamily = AmiriFont,
                        fontWeight = FontWeight.Bold,
                        fontSize = 16.sp,
                        color = SepGreenDeep,
                        maxLines = 1,
                        softWrap = false,
                        overflow = androidx.compose.ui.text.style.TextOverflow.Ellipsis,
                    )
                }
            }

            SepDivider()
            SepInfoSection(title = "الجزء", value = juz)
            SepDivider()
            SepInfoSection(title = "الحزب", value = hizb)
            SepDivider()
            SepInfoSection(title = "الربع", value = quarter)
            SepDivider()
            SepInfoSection(title = "الصفحة", value = page)

            Spacer(Modifier.size(4.dp))
            SepEndOrnament(Modifier.size(width = 22.dp, height = 44.dp))
        }
    }
}

/** لوحة صغيرة خضراء بحواف ذهبية تحمل عنوان القسم (الجزء / الحزب / الربع / الصفحة / سورة). */
@Composable
private fun SepTitlePlate(title: String) {
    Box(
        modifier = Modifier
            .clip(RoundedCornerShape(4.dp))
            .background(SepGreen)
            .border(0.75.dp, SepGoldBright, RoundedCornerShape(4.dp))
            .padding(horizontal = 5.dp, vertical = 0.5.dp),
        contentAlignment = Alignment.Center,
    ) {
        Text(
            text = title,
            color = Color(0xFFF7EFD8),
            fontSize = 8.sp,
            fontWeight = FontWeight.Bold,
            maxLines = 1,
            softWrap = false,
        )
    }
}

/** ميدالية هندسية إسلامية (مثمّن بإطار ذهبي) تحمل قيمة القسم بأرقام مشرقية. */
@Composable
private fun SepValueMedallion(value: Int) {
    Box(modifier = Modifier.size(25.dp), contentAlignment = Alignment.Center) {
        Canvas(modifier = Modifier.fillMaxSize()) {
            val path = octagonPath(size.width, size.height)
            drawPath(path, SepGold.copy(alpha = 0.08f))
            drawPath(path, SepGold, style = Stroke(width = 1.2.dp.toPx()))
        }
        Text(
            text = ArabicText.toEastern(value),
            fontFamily = AmiriFont,
            fontSize = 12.sp,
            fontWeight = FontWeight.Bold,
            color = SepGreenDeep,
            maxLines = 1,
            softWrap = false,
        )
    }
}

/** قسم من أقسام الفاصل: لوحة عنوان خضراء فوق ميدالية قيمة ذهبية. */
@Composable
private fun SepInfoSection(title: String, value: Int) {
    Column(horizontalAlignment = Alignment.CenterHorizontally) {
        SepTitlePlate(title)
        Spacer(Modifier.size(2.dp))
        SepValueMedallion(value)
    }
}

/** فاصل شعري ذهبي بين الأقسام مع حبّة صغيرة في الوسط (كرازخرف الأطراف الدقيقة). */
@Composable
private fun SepDivider() {
    Canvas(modifier = Modifier.padding(horizontal = 3.dp).size(width = 5.dp, height = 36.dp)) {
        val cx = size.width / 2f
        drawLine(
            color = SepGold.copy(alpha = 0.55f),
            start = Offset(cx, 0f),
            end = Offset(cx, size.height),
            strokeWidth = 0.8.dp.toPx(),
        )
        drawCircle(SepGoldBright, radius = 1.6.dp.toPx(), center = Offset(cx, size.height / 2f))
    }
}

/**
 * زخرفة طرفية متماثلة (تُستخدم في الجانبين): معيّن مركزي مذهّب يحتضن نجمة ثمانية
 * خضراء، تحيط به نقاط وقوسان أرابيسك أعلى وأسفل — بلوني الأخضر الداكن والذهبي.
 */
@Composable
private fun SepEndOrnament(modifier: Modifier = Modifier) {
    Canvas(modifier = modifier) {
        val w = size.width
        val h = size.height
        val cx = w / 2f
        val cy = h / 2f

        // خط وسطي شعري يربط الزخرفة بحواف الشريط
        drawLine(
            color = SepGold.copy(alpha = 0.4f),
            start = Offset(cx, 0f),
            end = Offset(cx, h),
            strokeWidth = 0.7.dp.toPx(),
        )

        // المعيّن المركزي (إطار ذهبي مزدوج بامتلاء كريمي معمّق)
        val r = min(w, h) * 0.34f
        val diamond = Path().apply {
            moveTo(cx, cy - r)
            lineTo(cx + r, cy)
            lineTo(cx, cy + r)
            lineTo(cx - r, cy)
            close()
        }
        drawPath(diamond, SepIvoryDeep)
        drawPath(diamond, SepGold, style = Stroke(width = 1.3.dp.toPx()))
        val r2 = r * 0.72f
        val diamond2 = Path().apply {
            moveTo(cx, cy - r2)
            lineTo(cx + r2, cy)
            lineTo(cx, cy + r2)
            lineTo(cx - r2, cy)
            close()
        }
        drawPath(diamond2, SepGoldBright.copy(alpha = 0.7f), style = Stroke(width = 0.7.dp.toPx()))

        // النجمة الثمانية الخضراء في قلب المعيّن
        val star = Path()
        val sr = r2 * 0.85f
        for (i in 0 until 16) {
            val angle = Math.toRadians(-90.0 + i * 360.0 / 16)
            val rad = if (i % 2 == 0) sr else sr * 0.42f
            val x = cx + (cos(angle) * rad).toFloat()
            val y = cy + (sin(angle) * rad).toFloat()
            if (i == 0) star.moveTo(x, y) else star.lineTo(x, y)
        }
        star.close()
        drawPath(star, SepGreen)
        // قلب النجمة بلمعان ذهبي
        drawCircle(SepGoldBright, radius = r2 * 0.16f, center = Offset(cx, cy))

        // ورقتان أرابيسك أعلى وأسفل (قوسان أخضران بطرف ذهبي)
        val leafR = w * 0.20f
        drawArc(
            color = SepGreen,
            startAngle = 180f, sweepAngle = 180f, useCenter = false,
            topLeft = Offset(cx - leafR, cy - r - leafR * 2.3f),
            size = Size(leafR * 2, leafR * 2),
            style = Stroke(width = 1.1.dp.toPx()),
        )
        drawArc(
            color = SepGreen,
            startAngle = 0f, sweepAngle = 180f, useCenter = false,
            topLeft = Offset(cx - leafR, cy + r + leafR * 0.3f),
            size = Size(leafR * 2, leafR * 2),
            style = Stroke(width = 1.1.dp.toPx()),
        )
        drawCircle(SepGold, radius = 1.4.dp.toPx(), center = Offset(cx, cy - r - leafR * 1.35f))
        drawCircle(SepGold, radius = 1.4.dp.toPx(), center = Offset(cx, cy + r + leafR * 1.35f))

        // نقطتان جانبيتان صغيرتان (لمسة أرابيسك هندسية)
        drawCircle(SepGreenDeep, radius = 1.1.dp.toPx(), center = Offset(cx - r - 2.5.dp.toPx(), cy))
        drawCircle(SepGreenDeep, radius = 1.1.dp.toPx(), center = Offset(cx + r + 2.5.dp.toPx(), cy))
    }
}

object SajdaAyahs {
    private val set = setOf(
        7 to 206, 13 to 15, 16 to 50, 17 to 109, 19 to 58,
        22 to 18, 22 to 77, 25 to 60, 27 to 26, 32 to 15,
        38 to 24, 41 to 38, 53 to 62, 84 to 21, 96 to 19,
    )

    fun isSajda(surah: Int, ayah: Int): Boolean = (surah to ayah) in set
}

fun formatMs(ms: Int): String {
    val total = (ms / 1000).coerceAtLeast(0)
    val m = total / 60
    val s = total % 60
    return "%d:%02d".format(m, s)
}
