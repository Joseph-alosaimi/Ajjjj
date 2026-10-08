/**
 * BottomBarGroupMenu - قائمة عمودية منبثقة تظهر فوق أحد أزرار شريط التنقل السفلي
 *
 * تُستخدم لتجميع عدة تبويبات تحت زر واحد في الشريط السفلي:
 * - زر «المكتب» يضم: الرئيسية، القضايا، الموكلين، الجلسات، التنبيهات، أعمال إدارية، الملفات.
 * - زر «المكتبة» يضم: الموسوعة، م.الراية، السنهوري، التعاليق.
 *
 * خصائص القائمة:
 * - تظهر فوق الزر مباشرةً (حافتها السفلية ملاصقة للحافة العلوية لشريط التنقل).
 * - عرضها مطابق تمامًا لعرض الزر الذي فُتحت منه.
 * - عناصرها بنفس تصميم أزرار الشريط السفلي (أيقونة داخل حاوية بيضاوية + تسمية أسفلها)
 *   مع الحفاظ على شارات الأعداد (التنبيهات والأعمال الإدارية).
 * - النقر على أي عنصر ينتقل إلى صفحته ويغلق القائمة.
 * - النقر على زر الفتح نفسه مرة أخرى، أو في أي مكان خارج القائمة، أو زر الرجوع — يغلق القائمة
 *   دون الخروج من التطبيق (أولوية إغلاق القائمة قبل تأكيد الخروج — إصلاح 2.5).
 * - ظهور/اختفاء القائمة بحركة expand/fade من الأسفل.
 *
 * ملاحظة عن الاتجاه (RTL): يُفرض اتجاه LTR على حاوية التموضع المطلق فقط حتى تُحسب
 * الإحداثيات من الحافة اليسرى للنافذة بشكل صحيح، بينما تُعاد لغة/اتجاه الواجهة الأصلي
 * (العربية RTL) لمحتوى القائمة نفسه فيبقى التنسيق عربيًا سليمًا.
 */
package com.josephlawyer.app.core.ui.components
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.MutableTransitionState
import androidx.compose.animation.core.tween
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.absoluteOffset
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Badge
import androidx.compose.material3.BadgedBox
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.ripple
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import androidx.compose.runtime.setValue

/**
 * طبقة تغطي الشاشة تعرض القائمة المنبثقة فوق الزر المحدد.
 *
 * @param items عناصر القائمة (بنفس نموذج تبويبات الشريط السفلي مع شاراتها)
 * @param currentRoute المسار الحالي لتمييز العنصر النشط
 * @param anchorBounds حدود زر الشريط السفلي الذي فُتحت منه القائمة (بإحداثيات جذر الواجهة)
 * @param onSelect يُستدعى عند اختيار عنصر (مع مسار صفحته)
 * @param onDismiss يُستدعى عند النقر خارج القائمة (أو على زر الفتح نفسه)
 */
@Composable
fun BottomBarGroupMenu(
    items: List<BottomTab>,
    currentRoute: String?,
    anchorBounds: Rect?,
    onSelect: (String) -> Unit,
    onDismiss: () -> Unit,
) {
    if (anchorBounds == null || items.isEmpty()) return

    val density = LocalDensity.current
    // اتجاه الواجهة الأصلي (RTL للعربية) — يُعاد تطبيقه على محتوى القائمة.
    val layoutDirection = LocalLayoutDirection.current

    val anchorLeft = with(density) { anchorBounds.left.toDp() }
    val anchorWidth = with(density) { anchorBounds.width.toDp() }
    // الحافة العلوية لشريط التنقل السفلي = أعلى الزر ناقص الحشوة العلوية للشريط،
    // فتستقر القائمة فوق الشريط مباشرةً دون فجوة أو تداخل.
    val menuBottom = (with(density) { anchorBounds.top.toDp() } - BottomBarVerticalPadding)
        .coerceAtLeast(0.dp)

    if (anchorWidth <= 0.dp || menuBottom <= 0.dp) return

    val scrimInteraction = remember { MutableInteractionSource() }
    val transitionState = remember { MutableTransitionState(false).apply { targetState = true } }

    Box(Modifier.fillMaxSize()) {
        // حجاب شفاف خفيف: يغطي فقط المساحة فوق شريط التنقل السفلي (حتى menuBottom)
        // ولا يغطي الشريط نفسه، حتى تصل النقرة الثانية على زر «المكتب»/«المكتبة»
        // إلى الزر الفعلي في الشريط السفلي بدل أن يعترضها هذا الحجاب — فتُفتح
        // بذلك أول صفحة في التبويب (الرئيسية/المكتبة) عند النقر مرة ثانية والقائمة
        // مفتوحة، بدل أن تكتفي النقرة الثانية بإغلاق القائمة فقط.
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .height(menuBottom)
                .align(Alignment.TopStart)
                .background(Color.Black.copy(alpha = 0.18f))
                .clickable(
                    interactionSource = scrimInteraction,
                    indication = null,
                    onClick = onDismiss,
                ),
        )

        // === إصلاح عدم ظهور القائمة عند تفعيل اللغة العربية (RTL) ===
        // المشكلة: صندوق القائمة (بعرض الزر فقط) كان ابنًا مباشرًا للحاوية الجذرية،
        // وفي الاتجاه العربي RTL تُحسب محاذاته الافتراضية (TopStart) من الحافة اليمنى،
        // فيبدأ من (عرض الشاشة - عرض الزر) ثم تضيف absoluteOffset إزاحة anchorLeft
        // نحو اليمين أيضًا، فتخرج القائمة بأكملها خارج حدود الشاشة ولا تظهر إطلاقًا.
        // الحل: حاوية وسيطة بحجم الشاشة كاملةً يُفرض عليها اتجاه LTR، فتُحسب محاذاة
        // صندوق القائمة داخلها من الحافة اليسرى دائمًا (x = 0) ثم تضعه absoluteOffset
        // عند anchorLeft بالضبط فوق الزر — في اللغتين العربية والإنجليزية على السواء.
        CompositionLocalProvider(LocalLayoutDirection provides LayoutDirection.Ltr) {
            Box(modifier = Modifier.fillMaxSize()) {
            Box(
                modifier = Modifier
                    .absoluteOffset(x = anchorLeft, y = 0.dp)
                    .width(anchorWidth)
                    .height(menuBottom),
                contentAlignment = Alignment.BottomStart,
            ) {
                CompositionLocalProvider(LocalLayoutDirection provides layoutDirection) {
                    AnimatedVisibility(
                        visibleState = transitionState,
                        enter = fadeIn(tween(120)) +
                            expandVertically(expandFrom = Alignment.Bottom, animationSpec = tween(170)),
                        exit = fadeOut(tween(90)) +
                            shrinkVertically(shrinkTowards = Alignment.Bottom, animationSpec = tween(120)),
                    ) {
                        Surface(
                            color = MaterialTheme.colorScheme.surfaceVariant,
                            tonalElevation = 3.dp,
                            shadowElevation = 12.dp,
                            shape = RoundedCornerShape(topStart = 16.dp, topEnd = 16.dp),
                            modifier = Modifier.fillMaxWidth(),
                        ) {
                            Column(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .verticalScroll(rememberScrollState())
                                    .padding(vertical = 6.dp),
                                horizontalAlignment = Alignment.CenterHorizontally,
                            ) {
                                items.forEach { item ->
                                    GroupMenuItem(
                                        item = item,
                                        selected = item.route == currentRoute,
                                        onClick = { onSelect(item.route) },
                                    )
                                }
                            }
                        }
                    }
                }
            }
            }
        }
    }
}

/**
 * عنصر واحد داخل القائمة المنبثقة — بنفس هوية أزرار الشريط السفلي:
 * أيقونة داخل حاوية بيضاوية ملوّنة عند التحديد، وتسمية أسفلها، مع شارة العدد إن وُجدت.
 */
@Composable
private fun GroupMenuItem(
    item: BottomTab,
    selected: Boolean,
    onClick: () -> Unit,
) {
    val interaction = remember { MutableInteractionSource() }

    val indicatorColor by animateColorAsState(
        targetValue = if (selected) {
            MaterialTheme.colorScheme.secondaryContainer
        } else {
            MaterialTheme.colorScheme.secondaryContainer.copy(alpha = 0f)
        },
        label = "menuIndicator",
    )
    val contentColor by animateColorAsState(
        targetValue = if (selected) {
            MaterialTheme.colorScheme.onSecondaryContainer
        } else {
            MaterialTheme.colorScheme.onSurfaceVariant
        },
        label = "menuContent",
    )

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .selectable(
                selected = selected,
                onClick = onClick,
                role = Role.Tab,
                interactionSource = interaction,
                indication = ripple(bounded = true),
            )
            .padding(horizontal = 3.dp, vertical = 5.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Box(
            modifier = Modifier.size(width = 48.dp, height = 28.dp),
            contentAlignment = Alignment.Center,
        ) {
            Surface(
                color = indicatorColor,
                shape = RoundedCornerShape(50),
                modifier = Modifier.size(width = 48.dp, height = 28.dp),
            ) {}
            if (item.badgeCount > 0) {
                BadgedBox(badge = { Badge { Text(item.badgeCount.toString()) } }) {
                    Icon(item.icon, contentDescription = item.label, tint = contentColor)
                }
            } else {
                Icon(item.icon, contentDescription = item.label, tint = contentColor)
            }
        }
        Spacer(Modifier.height(2.dp))
        Text(
            text = item.label,
            style = MaterialTheme.typography.labelMedium,
            fontWeight = if (selected) FontWeight.Bold else FontWeight.Normal,
            color = contentColor,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            textAlign = TextAlign.Center,
        )
    }
}
