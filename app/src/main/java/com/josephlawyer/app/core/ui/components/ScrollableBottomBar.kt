/**
 * ScrollableBottomBar - شريط تنقل سفلي قابل للتمرير الأفقي
 *
 * شريط NavigationBar القياسي في Material 3 يوزّع العناصر بالتساوي ويضغطها،
 * فتصبح التسميات غير مقروءة عند تجاوز 5 عناصر. هذا البديل يعرض العناصر في
 * صف قابل للتمرير الأفقي بحيث يمكن الوصول إلى القوائم الأخيرة (مثل "أونلاين")
 * بالسحب، مع الحفاظ على شكل ومظهر عناصر التنقل الأصلية:
 * - حاوية بيضاوية ملوّنة خلف أيقونة العنصر المحدد (كما في Material 3).
 * - شارات (Badges) لعرض الأعداد.
 * - تمرير تلقائي لإظهار العنصر المحدد بالكامل.
 */
package com.josephlawyer.app.core.ui.components
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Badge
import androidx.compose.material3.BadgedBox
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.ripple
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.snapshotFlow
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.boundsInRoot
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import kotlinx.coroutines.flow.first
import androidx.compose.runtime.setValue

/** الحشوة الرأسية داخل شريط التنقل السفلي — تُستخدم أيضًا لإرساء القوائم المنبثقة فوقه تمامًا */
val BottomBarVerticalPadding: Dp = 8.dp

/**
 * عنصر واحد في شريط التنقل السفلي
 *
 * @param childRoutes مسارات الصفحات المدرجة داخل قائمة منبثقة تُفتح من هذا الزر.
 *        تبقى فارغة للأزرار العادية التي تنتقل مباشرةً إلى صفحتها.
 */
data class BottomTab(
    val route: String,
    val label: String,
    val icon: ImageVector,
    val badgeCount: Int = 0,
    val childRoutes: List<String> = emptyList(),
)

/** هل يمثّل هذا الزر الصفحة المعروضة حاليًا (مباشرةً أو عبر إحدى صفحات قائمته المنبثقة)؟ */
fun BottomTab.matchesRoute(route: String?): Boolean =
    route != null && (route == this.route || route in childRoutes)

@Composable
fun ScrollableBottomBar(
    tabs: List<BottomTab>,
    currentRoute: String?,
    listState: LazyListState,
    /** مسار الزر الذي قائمته المنبثقة مفتوحة حاليًا (إن وُجد) */
    expandedRoute: String? = null,
    /** يُبلّغ عن حدود أزرار القوائم المنبثقة لتموضع القائمة فوقها بنفس عرضها */
    onAnchorBounds: (String, Rect) -> Unit = { _, _ -> },
    onSelect: (String) -> Unit,
) {
    if (tabs.isEmpty()) return
    // listState مرفوع إلى MainApp حتى يبقى موضع الشريط محفوظًا حتى عندما يختفي
    // الشريط داخل صفحة فرعية ثم يعود للظهور.

    // === عرض ثابت موحّد لجميع التبويبات ===
    // يُقاس العرض من نصّ مرجعي ثابت ("أعمال إدارية") بالخط العريض (حالة التحديد)،
    // ويُطبّق على كل التبويبات. تثبيت العرض على هذا النص المرجعي — بدل قياس أطول
    // تسمية فعلية — يضمن بقاء حجم أزرار التنقل ثابتًا حتى عند تغيير لغة التطبيق إلى
    // الإنجليزية (فلا يتغيّر العرض تبعًا لطول التسميات الإنجليزية).
    val textMeasurer = rememberTextMeasurer()
    val labelStyle = MaterialTheme.typography.labelMedium
    val density = LocalDensity.current
    val referenceLabel = "أعمال إدارية"
    val minTabWidth: Dp = remember(labelStyle, density) {
        val refWidthPx = textMeasurer.measure(
            text = referenceLabel,
            style = labelStyle.copy(fontWeight = FontWeight.Bold),
            maxLines = 1,
        ).size.width
        with(density) { refWidthPx.toDp() + 10.dp } // هامش جانبي بسيط
    }

    // === تمرير تلقائي لتوسيط التبويب المحدد ===
    // عند النقر على أي تبويب (أو تغيّر التبويب المحدد بأي طريقة تنقّل أخرى)
    // يُمرّر الشريط أفقيًا تلقائيًا بحيث يستقر التبويب المحدد في منتصف الشاشة
    // قدر الإمكان. التبويبات القريبة من طرفي الشريط (مثل: الرئيسية/القضايا/
    // الموكلين من جهة البداية، والسنهوري/التعاليق/أونلاين من جهة النهاية)
    // لا يمكن توسيطها لبلوغ التمرير أقصى حدّه، فيُقيّد التمرير تلقائيًا (clamp)
    // عند أقصى موضع متاح مع بقاء التبويب المحدد ظاهرًا بالكامل — وهو سلوك
    // animateScrollToItem الطبيعي عند تجاوز حدود القائمة. لا يعمل هذا التمرير
    // إلا لحظة تغيّر التبويب المحدد، فلا يمس وظيفة السحب اليدوي للشريط إطلاقًا،
    // ولا يغيّر عدد التبويبات أو أحجامها أو ترتيبها أو تصميمها.
    LaunchedEffect(currentRoute) {
        val selectedIndex = tabs.indexOfFirst { it.matchesRoute(currentRoute) }
        if (selectedIndex < 0) return@LaunchedEffect
        // انتظار أول قياس فعلي للقائمة (عند أول تركيب قد لا يكون التخطيط جاهزًا بعد)
        snapshotFlow { listState.layoutInfo }
            .first { it.viewportEndOffset - it.viewportStartOffset > 0 && it.visibleItemsInfo.isNotEmpty() }
        val info = listState.layoutInfo
        val viewportWidth = info.viewportEndOffset - info.viewportStartOffset
        // جميع التبويبات بعرض موحّد، فيُقرأ العرض من أي عنصر ظاهر.
        val tabWidthPx = info.visibleItemsInfo.first().size
        // إزاحة سالبة تضع بداية التبويب عند (منتصف الشاشة - نصف عرض التبويب)
        // أي توسيط التبويب تمامًا، مع قصّ تلقائي عند طرفي القائمة.
        val centerOffset = -((viewportWidth - tabWidthPx) / 2)
        listState.animateScrollToItem(selectedIndex, centerOffset)
    }

    Surface(
        color = MaterialTheme.colorScheme.surfaceVariant,
        tonalElevation = 3.dp,
        shadowElevation = 8.dp,
    ) {
        BoxWithConstraints(modifier = Modifier.fillMaxWidth()) {
            // === توزيع الأزرار على كامل عرض الشريط ===
            // بعد تجميع التبويبات تحت أزرار «المكتب» و«المكتبة» صار عددها قليلاً، فتُوسَّع
            // أعرضها بالتساوي لتملأ الشريط بدل تكدّسها في أحد طرفيه. ويبقى العرض المرجعي
            // (المقاس من "أعمال إدارية") حدًّا أدنى يمنع ضغط التسميات لو زاد عدد الأزرار.
            val spacing = 1.dp
            val evenWidth = (maxWidth - 8.dp - spacing * (tabs.size - 1)) / tabs.size
            val uniformTabWidth: Dp = if (evenWidth > minTabWidth) evenWidth else minTabWidth

            LazyRow(
                state = listState,
                modifier = Modifier
                    .fillMaxWidth()
                    .navigationBarsPadding()
                    .padding(vertical = BottomBarVerticalPadding),
                contentPadding = PaddingValues(horizontal = 4.dp),
                reverseLayout = false,
                horizontalArrangement = Arrangement.spacedBy(spacing),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                itemsIndexed(tabs, key = { _, t -> t.route }) { _, tab ->
                    BottomTabItem(
                        tab = tab,
                        selected = tab.matchesRoute(currentRoute),
                        expanded = tab.route == expandedRoute,
                        tabWidth = uniformTabWidth,
                        onAnchorBounds = onAnchorBounds,
                        onClick = { onSelect(tab.route) },
                    )
                }
            }
        }
    }
}

@Composable
private fun BottomTabItem(
    tab: BottomTab,
    selected: Boolean,
    expanded: Boolean,
    tabWidth: Dp,
    onAnchorBounds: (String, Rect) -> Unit,
    onClick: () -> Unit,
) {
    val interaction = remember { MutableInteractionSource() }
    // زر القائمة المنبثقة يظهر نشطًا أيضًا أثناء فتح قائمته
    val active = selected || expanded

    val indicatorColor by animateColorAsState(
        targetValue = if (active) {
            MaterialTheme.colorScheme.secondaryContainer
        } else {
            MaterialTheme.colorScheme.secondaryContainer.copy(alpha = 0f)
        },
        label = "indicator",
    )
    val contentColor by animateColorAsState(
        targetValue = if (active) {
            MaterialTheme.colorScheme.onSecondaryContainer
        } else {
            MaterialTheme.colorScheme.onSurfaceVariant
        },
        label = "content",
    )
    val indicatorWidth by animateDpAsState(
        targetValue = if (active) 52.dp else 40.dp,
        label = "indicatorWidth",
    )

    // أزرار القوائم المنبثقة فقط تُبلّغ عن حدودها ليُرسى المنبثق فوقها بنفس عرضها
    val anchorModifier = if (tab.childRoutes.isNotEmpty()) {
        Modifier.onGloballyPositioned { onAnchorBounds(tab.route, it.boundsInRoot()) }
    } else {
        Modifier
    }

    // عرض موحّد لكل التبويبات (بعرض أطول تسمية — "أعمال إدارية")
    // بحيث تتساوى أحجام أزرار التنقل السفلية جميعها
    Column(
        modifier = Modifier
            .width(tabWidth)
            .then(anchorModifier)
            .selectable(
                selected = active,
                onClick = onClick,
                role = Role.Tab,
                interactionSource = interaction,
                indication = ripple(bounded = false, radius = 36.dp),
            )
            .padding(horizontal = 3.dp, vertical = 4.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Box(
            modifier = Modifier
                .size(width = indicatorWidth, height = 30.dp),
            contentAlignment = Alignment.Center,
        ) {
            Surface(
                color = indicatorColor,
                shape = RoundedCornerShape(50),
                modifier = Modifier.size(width = indicatorWidth, height = 30.dp),
            ) {}
            if (tab.badgeCount > 0) {
                BadgedBox(badge = { Badge { Text(tab.badgeCount.toString()) } }) {
                    Icon(tab.icon, contentDescription = tab.label, tint = contentColor)
                }
            } else {
                Icon(tab.icon, contentDescription = tab.label, tint = contentColor)
            }
        }
        Spacer(Modifier.height(4.dp))
        Text(
            text = tab.label,
            style = MaterialTheme.typography.labelMedium,
            fontWeight = if (active) FontWeight.Bold else FontWeight.Normal,
            color = contentColor,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
        )
    }
}
