package com.josephlawyer.app.library

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.wrapContentWidth
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.zIndex
import com.josephlawyer.app.library.encyclopedia.AlternativeViewPositionStore
import kotlinx.coroutines.delay

/**
 * زر حقيقي أعلى يسار الصفحة (7 ثوانٍ) للعودة لآخر موضع قراءة.
 * يُستدعى داخل Box يملأ الشاشة ليظهر فوق المحتوى.
 */
@Composable
fun ResumeReadingBanner(
    positionKey: String,
    onResume: (AlternativeViewPositionStore.Position) -> Unit,
    modifier: Modifier = Modifier,
) {
    val saved = remember(positionKey) { AlternativeViewPositionStore.get(positionKey) }
    val hasValidPosition = saved != null && (saved.firstVisibleItemIndex > 0 || saved.firstVisibleItemOffset > 0)
    var visible by remember(positionKey) { mutableStateOf(hasValidPosition) }
    LaunchedEffect(positionKey, saved) {
        if (hasValidPosition) {
            visible = true
            delay(10_000)
            visible = false
        }
    }
    Box(modifier = modifier.fillMaxSize().zIndex(20f)) {
        AnimatedVisibility(
            visible = visible && hasValidPosition,
            enter = fadeIn(),
            exit = fadeOut(),
            modifier = Modifier
                .align(Alignment.TopEnd)
                .padding(end = 12.dp, top = 10.dp),
        ) {
            Surface(
                color = Color(0xCC1565C0),
                shape = RoundedCornerShape(10.dp),
                shadowElevation = 6.dp,
                modifier = Modifier
                    .wrapContentWidth()
                    .clickable {
                        saved?.let {
                            onResume(it)
                            visible = false
                        }
                    },
            ) {
                Text(
                    text = "انقر هنا للعودة إلى\nالصفحة التي كنت فيها",
                    color = Color.White,
                    fontWeight = FontWeight.Bold,
                    textAlign = androidx.compose.ui.text.style.TextAlign.Center,
                    modifier = Modifier.padding(horizontal = 14.dp, vertical = 10.dp),
                )
            }
        }
    }
}
