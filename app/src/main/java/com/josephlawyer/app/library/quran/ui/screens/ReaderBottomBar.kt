@file:OptIn(ExperimentalMaterial3Api::class, ExperimentalFoundationApi::class)
package com.josephlawyer.app.library.quran.ui.screens

import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.material.icons.outlined.Apps
import androidx.compose.material.icons.outlined.Close
import androidx.compose.ui.layout.LayoutCoordinates
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.foundation.background
import androidx.compose.foundation.combinedClickable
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
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.MenuBook
import androidx.compose.material.icons.filled.BookmarkAdded
import androidx.compose.material.icons.outlined.BookmarkAdd
import androidx.compose.material.icons.outlined.ChevronLeft
import androidx.compose.material.icons.outlined.ChevronRight
import androidx.compose.material.icons.outlined.PlayArrow
import androidx.compose.material.icons.outlined.Tune
import androidx.compose.material.icons.outlined.Fullscreen
import androidx.compose.material.icons.outlined.FullscreenExit
import androidx.compose.material3.ExtendedFloatingActionButton
import androidx.compose.material3.FilledIconButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButtonDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.josephlawyer.app.library.quran.data.ArabicText
import com.josephlawyer.app.library.quran.data.Surah
import kotlin.math.roundToInt
import androidx.compose.runtime.getValue
import androidx.compose.runtime.setValue

// ─────────────────────────── الشريط السفلي والأزرار العائمة ───────────────────────────

/** حجم وخصائص الزرين العائمين الموحّدين (التكبير/القائمة) — نفس القياس للتناسق. */
private val GhostButtonSize = 36.dp
private val GhostIconSize = 18.dp
private const val GHOST_NORMAL_ALPHA = 0.30f
private const val GHOST_IDLE_ALPHA = 0.08f

@Composable
internal fun ReaderBottomBar(
    mode: String,
    page: Int,
    surah: Surah?,
    fontScale: Float,
    onFontScale: (Float) -> Unit,
    isFullscreen: Boolean = false,
    onToggleFullscreen: () -> Unit = {},
    menuExpanded: Boolean = false,
    onToggleMenu: () -> Unit = {},
    controlsDim: Boolean = false,
    onMenuTogglePositioned: (LayoutCoordinates) -> Unit = {},
    positionLabel: String? = null,
    /** في «السورة كاملة» و«آيات في أسطر»: الزران ينتقلان بين السور، وزر «التالي» بنفس مظهر «السابق». */
    surahNavigation: Boolean = false,
    canPrev: Boolean = true,
    canNext: Boolean = true,
    onPrev: () -> Unit,
    onNext: () -> Unit,
    onJump: () -> Unit,
    onOpenSettings: () -> Unit,
    showFontControls: Boolean = true,
    ink: androidx.compose.ui.graphics.Color,
    header: androidx.compose.ui.graphics.Color,
    background: androidx.compose.ui.graphics.Color,
) {
    Surface(color = background, tonalElevation = 0.dp) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 12.dp, vertical = 6.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween,
        ) {
            FilledIconButton(
                onClick = onPrev,
                enabled = canPrev,
                colors = IconButtonDefaults.filledIconButtonColors(
                    containerColor = MaterialTheme.colorScheme.primaryContainer,
                    contentColor = MaterialTheme.colorScheme.primary,
                ),
                modifier = Modifier.size(44.dp),
            ) {
                Icon(
                    Icons.Outlined.ChevronRight,
                    contentDescription = if (surahNavigation) "السورة السابقة" else "الصفحة السابقة",
                )
            }
            Spacer(Modifier.width(6.dp))
            // زر ملء الشاشة — أيقونة صغيرة شفافة بجوار «اضغط للانتقال» من جهة اليمين
            GhostControlButton(
                onClick = onToggleFullscreen,
                icon = if (isFullscreen) Icons.Outlined.FullscreenExit else Icons.Outlined.Fullscreen,
                contentDescription = if (isFullscreen) "الخروج من ملء الشاشة" else "ملء الشاشة",
                dimmed = controlsDim,
                // يطابق لون خلفية زر القائمة في حالتي فتح القائمة وإغلاقها.
                active = menuExpanded,
            )
            Column(
                Modifier
                    .weight(1f)
                    .combinedClickable(onClick = onJump),
                horizontalAlignment = Alignment.CenterHorizontally,
            ) {
                if (mode == "mushaf" || mode == READING_MODE_IMAD) {
                    Text(
                        "صفحة ${ArabicText.toEastern(page)} / ${ArabicText.toEastern(PAGE_COUNT)}",
                        style = MaterialTheme.typography.labelLarge,
                        color = ink,
                    )
                    Text(
                        if (mode == READING_MODE_IMAD) "اضغط للانتقال إلى صفحة  •  اسحب للتقليب" else "اضغط للانتقال إلى صفحة",
                        style = MaterialTheme.typography.labelSmall,
                        color = header,
                    )
                } else {
                    Text(
                        "سورة ${surah?.nameAr ?: ""}",
                        style = MaterialTheme.typography.labelLarge,
                        color = ink,
                    )
                    Text(
                        positionLabel
                            ?: "اضغط للانتقال إلى آية  •  ${ArabicText.toEastern(surah?.number ?: 1)} / ١١٤",
                        style = MaterialTheme.typography.labelSmall,
                        color = header,
                    )
                }
                Spacer(Modifier.height(2.dp))
                // ترتيب RTL: ضبط في اليمين، ثم أ+ للتكبير، ثم النسبة، ثم أ− للتصغير في الشمال
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Surface(
                        onClick = onOpenSettings,
                        shape = RoundedCornerShape(10.dp),
                        color = MaterialTheme.colorScheme.primaryContainer,
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 8.dp, vertical = 2.dp),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Icon(
                                Icons.Outlined.Tune,
                                contentDescription = "ضبط القراءة",
                                tint = MaterialTheme.colorScheme.primary,
                                modifier = Modifier.size(16.dp),
                            )
                            Spacer(Modifier.width(4.dp))
                            Text(
                                "ضبط",
                                style = MaterialTheme.typography.labelMedium,
                                color = MaterialTheme.colorScheme.primary,
                                fontWeight = FontWeight.Bold,
                            )
                        }
                    }
                    if (showFontControls) {
                        Spacer(Modifier.width(10.dp))
                        FontStepButton("أ+", "تكبير الخط") { onFontScale(0.05f) }
                        Spacer(Modifier.width(4.dp))
                        Text(
                            "${ArabicText.toEastern((fontScale * 100).roundToInt())}٪",
                            style = MaterialTheme.typography.labelSmall,
                            color = header,
                        )
                        Spacer(Modifier.width(4.dp))
                        FontStepButton("أ−", "تصغير الخط") { onFontScale(-0.05f) }
                    } else {
                        Spacer(Modifier.width(10.dp))
                        Text(
                            "رسم مصحف المدينة — ١٥ سطرًا",
                            style = MaterialTheme.typography.labelSmall,
                            color = header,
                            maxLines = 1,
                        )
                    }
                }
            }
            // زر القائمة — صغير شفاف في الجهة اليسرى من الشريط، مقابل زر التكبير وبنفس حجمه
            GhostControlButton(
                onClick = onToggleMenu,
                icon = if (menuExpanded) Icons.Outlined.Close else Icons.Outlined.Apps,
                contentDescription = if (menuExpanded) "إخفاء الأزرار" else "إظهار الأزرار",
                dimmed = controlsDim,
                active = menuExpanded,
                modifier = Modifier.onGloballyPositioned(onMenuTogglePositioned),
            )
            Spacer(Modifier.width(6.dp))
            FilledIconButton(
                onClick = onNext,
                enabled = canNext,
                // يطابق زر «التالي» زر «السابق» خلفيةً ولونًا في جميع طرق العرض.
                colors = IconButtonDefaults.filledIconButtonColors(
                    containerColor = MaterialTheme.colorScheme.primaryContainer,
                    contentColor = MaterialTheme.colorScheme.primary,
                ),
                modifier = Modifier.size(44.dp),
            ) {
                Icon(
                    Icons.Outlined.ChevronLeft,
                    contentDescription = if (surahNavigation) "السورة التالية" else "الصفحة التالية",
                )
            }
        }
    }
}

@Composable
private fun FontStepButton(label: String, contentDesc: String, onClick: () -> Unit) {
    Surface(
        onClick = onClick,
        shape = RoundedCornerShape(10.dp),
        color = MaterialTheme.colorScheme.primaryContainer,
    ) {
        Box(
            modifier = Modifier.padding(horizontal = 10.dp, vertical = 2.dp),
            contentAlignment = Alignment.Center,
        ) {
            Text(
                label,
                style = MaterialTheme.typography.labelMedium,
                color = MaterialTheme.colorScheme.primary,
                fontWeight = FontWeight.Bold,
            )
        }
    }
}

/**
 * زر تحكم شبحي موحّد (ملء الشاشة/قائمة): دائري صغير شفاف بقياس ثابت.
 * عند [dimmed] (خمول ٤ ثوانٍ بلا تفاعل) يصبح شديد الشفافية بحركة سلسة،
 * وعند [active] (قائمة مفتوحة/ملء شاشة) يزداد وضوحًا قليلًا،
 * وعند [transparent] تختفي الخلفية تمامًا ويبقى الرمز وحده بلون السمة الأساسي.
 */
@Composable
internal fun GhostControlButton(
    onClick: () -> Unit,
    icon: ImageVector,
    contentDescription: String,
    dimmed: Boolean,
    active: Boolean = false,
    transparent: Boolean = false,
    modifier: Modifier = Modifier,
) {
    val containerAlpha by animateFloatAsState(
        targetValue = when {
            transparent -> 0f
            dimmed -> GHOST_IDLE_ALPHA
            active -> 0.85f
            else -> GHOST_NORMAL_ALPHA
        },
        label = "ghostContainerAlpha",
    )
    val iconAlpha by animateFloatAsState(
        targetValue = if (dimmed) 0.35f else 1f,
        label = "ghostIconAlpha",
    )
    val iconColor = if (transparent) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onPrimary
    Surface(
        onClick = onClick,
        shape = CircleShape,
        color = MaterialTheme.colorScheme.primary.copy(alpha = containerAlpha),
        shadowElevation = 0.dp,
        modifier = modifier.size(GhostButtonSize),
    ) {
        Box(contentAlignment = Alignment.Center) {
            Icon(
                icon,
                contentDescription = contentDescription,
                tint = iconColor.copy(alpha = iconAlpha),
                modifier = Modifier.size(GhostIconSize),
            )
        }
    }
}

/** عناصر القائمة العائمة الثلاثة (حفظ الصفحة / الفهرس / تلاوة) — تتوسع فوق زر القائمة. */
@Composable
internal fun FabMenuItems(
    isPageSaved: Boolean,
    onToggleSavePage: () -> Unit,
    onOpenIndex: () -> Unit,
    onPlayCurrent: () -> Unit,
) {
    Column(
        horizontalAlignment = Alignment.End,
        verticalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        // زر حفظ الصفحة الحالية (تبديل: حفظ ↔ إلغاء الحفظ)
        ExtendedFloatingActionButton(
            onClick = onToggleSavePage,
            containerColor = MaterialTheme.colorScheme.primary,
            contentColor = MaterialTheme.colorScheme.onPrimary,
            icon = {
                Icon(
                    if (isPageSaved) Icons.Filled.BookmarkAdded else Icons.Outlined.BookmarkAdd,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.onPrimary,
                )
            },
            text = {
                Text(
                    if (isPageSaved) "إلغاء الحفظ" else "حفظ الصفحة",
                    color = MaterialTheme.colorScheme.onPrimary,
                    fontSize = 11.sp,
                    maxLines = 1,
                    softWrap = false,
                )
            },
            modifier = Modifier.width(132.dp),
        )

        // زر الفهرس
        ExtendedFloatingActionButton(
            onClick = onOpenIndex,
            containerColor = MaterialTheme.colorScheme.primary,
            contentColor = MaterialTheme.colorScheme.onPrimary,
            icon = {
                Icon(
                    Icons.AutoMirrored.Outlined.MenuBook,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.onPrimary,
                )
            },
            text = {
                Text(
                    "الفهرس",
                    color = MaterialTheme.colorScheme.onPrimary,
                    maxLines = 1,
                    softWrap = false,
                )
            },
            modifier = Modifier.width(132.dp),
        )

        // زر تشغيل التلاوة
        ExtendedFloatingActionButton(
            onClick = onPlayCurrent,
            containerColor = MaterialTheme.colorScheme.primary,
            contentColor = MaterialTheme.colorScheme.onPrimary,
            icon = {
                Icon(
                    Icons.Outlined.PlayArrow,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.onPrimary,
                )
            },
            text = {
                Text(
                    "تلاوة",
                    color = MaterialTheme.colorScheme.onPrimary,
                    maxLines = 1,
                    softWrap = false,
                )
            },
            modifier = Modifier.width(132.dp),
        )
    }
}
