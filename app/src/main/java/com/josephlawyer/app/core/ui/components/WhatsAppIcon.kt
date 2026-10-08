package com.josephlawyer.app.core.ui.components

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.size
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Fill
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp

/** أيقونة واتساب تقريبية (دائرة خضراء + فقاعة دردشة). */
@Composable
fun WhatsAppIcon(
    modifier: Modifier = Modifier.size(24.dp),
    tint: Color = Color(0xFF25D366),
) {
    Canvas(modifier = modifier) {
        val w = size.minDimension
        val cx = size.width / 2f
        val cy = size.height / 2f
        // دائرة خلفية
        drawCircle(color = tint, radius = w * 0.48f, center = Offset(cx, cy))
        // فقاعة بيضاء
        val bubble = Path().apply {
            val r = w * 0.28f
            addOval(
                androidx.compose.ui.geometry.Rect(
                    offset = Offset(cx - r * 0.85f, cy - r * 0.95f),
                    size = Size(r * 1.7f, r * 1.55f),
                )
            )
            // ذيل الفقاعة
            moveTo(cx - r * 0.55f, cy + r * 0.35f)
            lineTo(cx - r * 0.95f, cy + r * 0.95f)
            lineTo(cx - r * 0.15f, cy + r * 0.55f)
            close()
        }
        drawPath(bubble, color = Color.White, style = Fill)
        // سماعة هاتف مبسطة داخل الفقاعة
        drawArc(
            color = tint,
            startAngle = 200f,
            sweepAngle = 140f,
            useCenter = false,
            topLeft = Offset(cx - w * 0.12f, cy - w * 0.14f),
            size = Size(w * 0.28f, w * 0.28f),
            style = Stroke(width = w * 0.06f, cap = StrokeCap.Round),
        )
    }
}
