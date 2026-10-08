@file:OptIn(ExperimentalMaterial3Api::class, ExperimentalFoundationApi::class)
package com.josephlawyer.app.library.quran.ui.screens

import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.gestures.detectVerticalDragGestures
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.wrapContentWidth
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.ui.AbsoluteAlignment
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalDensity
import kotlin.math.abs
import kotlin.math.min
import kotlin.math.sign
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import kotlin.math.roundToInt
import kotlinx.coroutines.launch
import androidx.compose.runtime.getValue
import androidx.compose.runtime.setValue

// ─────────────────────────── شريط التمرير الجانبي ───────────────────────────

/**
 * شريط تمرير رأسي شفاف على حافة الشاشة.
 * - النقر العادي عليه لا يفعل شيئًا (لا قفز في القراءة).
 * - يعمل فقط بالضغط والسحب الفعلي: السحب النسبي من الموضع الحالي؛ الحركة البطيئة القصيرة
 *   تنقل صفحةً صفحة، والسحب الطويل السريع ينتقل بمقدار متناسب مع المسافة — دون قفزات غير مقصودة.
 */
@Composable
internal fun ReaderScrollbar(
    listState: androidx.compose.foundation.lazy.LazyListState,
    totalItems: Int,
    thumbColor: androidx.compose.ui.graphics.Color,
    labelColor: androidx.compose.ui.graphics.Color,
    labelBackground: androidx.compose.ui.graphics.Color,
    labelOf: (Int) -> String,
    onDragStateChanged: (Boolean) -> Unit = {},
    modifier: Modifier = Modifier,
) {
    val scope = rememberCoroutineScope()
    val density = LocalDensity.current
    val count = totalItems.coerceAtLeast(1)
    val maxIndex = (count - 1).coerceAtLeast(0)

    var dragging by remember { mutableStateOf(false) }
    var trackHeightPx by remember { mutableFloatStateOf(0f) }
    // الموضع المتراكم أثناء السحب (بوحدة الفهرس، عشري لدقّة الحركة البطيئة)
    var dragIndex by remember { mutableFloatStateOf(0f) }

    val thumbHeight = 56.dp
    val thumbPx = with(density) { thumbHeight.toPx() }

    val currentIndex = listState.firstVisibleItemIndex.coerceIn(0, maxIndex)
    val fraction = if (maxIndex == 0) 0f
    else (if (dragging) dragIndex else currentIndex.toFloat()) / maxIndex.toFloat()

    val targetAlpha = when {
        dragging -> 0.9f
        listState.isScrollInProgress -> 0.55f
        else -> 0.28f
    }
    val thumbAlpha by animateFloatAsState(targetValue = targetAlpha, label = "scrollbarAlpha")

    Box(
        modifier = modifier
            .onSizeChanged { trackHeightPx = it.height.toFloat() }
            .pointerInput(maxIndex) {
                detectVerticalDragGestures(
                    onDragStart = {
                        dragging = true
                        dragIndex = listState.firstVisibleItemIndex.coerceIn(0, maxIndex).toFloat()
                        onDragStateChanged(true)
                    },
                    onDragEnd = {
                        dragging = false
                        onDragStateChanged(false)
                    },
                    onDragCancel = {
                        dragging = false
                        onDragStateChanged(false)
                    },
                    onVerticalDrag = { change, dy ->
                        change.consume()
                        if (maxIndex == 0) return@detectVerticalDragGestures
                        val usable = (trackHeightPx - thumbPx).coerceAtLeast(1f)
                        val itemsPerPx = maxIndex.toFloat() / usable
                        val raw = dy * itemsPerPx
                        // حركة بطيئة قصيرة → خطوة واحدة على الأكثر لكل حدث (تنقّل صفحةً صفحة)
                        val delta = if (abs(dy) < 4f) sign(dy) * min(abs(raw), 1f) else raw
                        dragIndex = (dragIndex + delta).coerceIn(0f, maxIndex.toFloat())
                        val target = dragIndex.roundToInt().coerceIn(0, maxIndex)
                        if (target != listState.firstVisibleItemIndex) {
                            scope.launch { listState.scrollToItem(target) }
                        }
                    },
                )
            },
    ) {
        val travelPx = (trackHeightPx - thumbPx).coerceAtLeast(0f)
        val offsetY = with(density) { (travelPx * fraction.coerceIn(0f, 1f)).toDp() }

        // مقبض الشريط (شفاف)
        Box(
            Modifier
                .align(Alignment.TopCenter)
                .offset(y = offsetY)
                .width(5.dp)
                .height(thumbHeight)
                .clip(RoundedCornerShape(3.dp))
                .background(thumbColor.copy(alpha = thumbAlpha)),
        )

        // بطاقة الموضع أثناء السحب فقط
        if (dragging) {
            val idx = dragIndex.roundToInt().coerceIn(0, maxIndex)
            Surface(
                color = labelBackground.copy(alpha = 0.96f),
                contentColor = labelColor,
                shape = RoundedCornerShape(10.dp),
                tonalElevation = 2.dp,
                shadowElevation = 3.dp,
                border = BorderStroke(1.dp, thumbColor.copy(alpha = 0.6f)),
                modifier = Modifier
                    .align(AbsoluteAlignment.TopLeft)
                    .offset(x = 14.dp, y = offsetY + (thumbHeight - 28.dp) / 2)
                    .wrapContentWidth(unbounded = true),
            ) {
                Text(
                    labelOf(idx),
                    style = MaterialTheme.typography.labelMedium,
                    fontWeight = FontWeight.Bold,
                    maxLines = 1,
                    softWrap = false,
                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp),
                )
            }
        }
    }
}
