package com.josephlawyer.app.tools.common
import com.josephlawyer.app.tools.common.*
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.stopScroll
import androidx.compose.foundation.gestures.snapping.rememberSnapFlingBehavior
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshotFlow
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.filterNotNull
import kotlin.math.abs

/**
 * عجلة تاريخ أصلية بـ Compose. بخلاف Android NumberPicker لا تفقد نصوصها عندما
 * يعاد تدوير عنصر LazyColumn الأب، كما تحافظ على القيمة المختارة بعد الرجوع للشاشة.
 *
 * === إصلاح جذري: تعليق/تجاهل التحديث الخارجي (مثل زر «اليوم») مع نطاقات كبيرة ===
 * السبب الجذري للعطل السابق: كانت حركة التصحيح البرمجي (الانتقال للقيمة المطلوبة من
 * خارج العجلة، كزر «اليوم» أو التبديل بين الاتجاهين) مشروطة بعدم وجود تمرير جارٍ
 * (`!state.isScrollInProgress`). في نطاقات كبيرة مثل السنوات (1900-2100)، يستغرق
 * استقرار حركة الانزلاق (fling) وقتًا أطول من نطاقات صغيرة كاليوم/الشهر، فإذا وصل
 * طلب خارجي (نقرة «اليوم») بينما عجلة السنة لا تزال مستقرة من تمرير سابق (كتمرير
 * المستخدم إلى ما قبل عام 2000)، كان الشرط يُسقط الطلب بالكامل دون أي محاولة لاحقة —
 * فتبقى عجلة السنة عالقة بصريًا على قيمتها القديمة بينما تتحرك عجلتا اليوم والشهر
 * بصورة طبيعية (لأن نطاقيهما صغيران فيستقران فورًا). والأسوأ: عند استقرار عجلة السنة
 * أخيرًا على موضعها القديم، كان راصد `snapshotFlow` يكتشف أن القيمة المرصودة تخالف
 * القيمة المطلوبة الجديدة فيُعيد إرسال القيمة القديمة عبر onValueChange، فتتراجع
 * الحالة الفعلية (year) إلى القيمة القديمة خطأً — وهذا هو «التعليق» الموصوف.
 *
 * الحل: تمييز صريح بين تغيّرين مختلفين تمامًا في القيمة الواردة [value]:
 * 1) تغيّر «صادر عن العجلة نفسها» (نتيجة تمرير المستخدم) — تُسجَّل هذه القيمة في
 *    [lastReportedValue] لحظة إرسالها عبر onValueChange، فإذا عاد نفس الرقم كمعامل
 *    value لاحقًا (وهو المتوقع، لأن المستدعي في الأعلى غالبًا يخزّنها كما هي) لا حاجة
 *    لأي حركة تصحيحية — العجلة تبقى في مكانها كما تركها المستخدم دون أي تدخل.
 * 2) تغيّر «خارجي» (قيمة تختلف عن آخر ما أرسلته العجلة نفسها) — يعني هذا حتمًا أن
 *    طرفًا خارجيًا (زر «اليوم»، تبديل الاتجاه، ضبط اليوم الأقصى بعد تغيير الشهر...)
 *    طلب قيمة جديدة صريحة. في هذه الحالة تُوقَف فورًا أي حركة انزلاق جارية
 *    (`stopScroll`) ثم يُنفَّذ انتقال مباشر (`scrollToItem`) دون أي شرط على حالة
 *    التمرير الحالية، ويُحدَّث [lastReportedValue] فورًا لمطابقة الهدف الجديد؛ فحتى
 *    إذا استقرت طبقة العرض بعد ذلك ورصد `snapshotFlow` نفس القيمة المطلوبة، لا يُعاد
 *    إرسالها مجددًا لأنها متطابقة مسبقًا. هذا يمنع كليًا حلقة التراجع/التعليق الموصوفة،
 *    بصرف النظر عن حجم نطاق العجلة أو موضعها الحالي.
 */
@Composable
internal fun DateWheelPicker(
    minValue: Int,
    maxValue: Int,
    value: Int,
    labels: List<String>,
    modifier: Modifier = Modifier,
    onValueChange: (Int) -> Unit,
) {
    val safeValue = value.coerceIn(minValue, maxValue)
    val values = (minValue..maxValue).toList()
    val state = rememberLazyListState(initialFirstVisibleItemIndex = safeValue - minValue)
    val latestOnChange by rememberUpdatedState(onValueChange)
    val latestSelectedValue by rememberUpdatedState(safeValue)
    val snap = rememberSnapFlingBehavior(lazyListState = state)

    // آخر قيمة أرسلتها العجلة نفسها عبر onValueChange نتيجة تمرير المستخدم — انظر
    // شرح الإصلاح أعلى الدالة. تبدأ مطابقة للقيمة الابتدائية لأن العجلة تُنشأ عليها.
    var lastReportedValue by remember { mutableStateOf(safeValue) }

    LaunchedEffect(safeValue, minValue, maxValue) {
        // القيمة الواردة تطابق آخر ما أرسلته العجلة نفسها: هذا صدى طبيعي لتمرير
        // المستخدم وليس طلبًا خارجيًا، فلا حاجة لأي حركة تصحيحية قد تقاطع تمريره.
        if (safeValue == lastReportedValue) return@LaunchedEffect

        // طلب خارجي فعلي (قيمة مختلفة عن آخر ما أرسلته العجلة) — ننفّذه فورًا
        // بصرف النظر تمامًا عن حالة التمرير الحالية؛ نوقف أي انزلاق جارٍ أولًا
        // لضمان انتقال نظيف دون تضارب حركتين على نفس حالة القائمة.
        val target = (safeValue - minValue).coerceIn(0, values.lastIndex)
        state.stopScroll()
        state.scrollToItem(target)
        lastReportedValue = safeValue
    }

    LaunchedEffect(state, minValue, maxValue) {
        snapshotFlow {
            val info = state.layoutInfo
            val center = (info.viewportStartOffset + info.viewportEndOffset) / 2
            info.visibleItemsInfo.minByOrNull { item ->
                abs((item.offset + item.size / 2) - center)
            }?.index
        }
            .filterNotNull()
            .distinctUntilChanged()
            .collect { index ->
                val centeredValue = (minValue + index).coerceIn(minValue, maxValue)
                // لا نرسل حدثًا عند إنشاء العجلة أو إعادتها بعد تمرير الصفحة إذا
                // كانت القيمة في المركز هي القيمة المحفوظة نفسها. كان هذا الحدث
                // الوهمي يمسح نتيجة «حساب المدة» عند ظهور عجلات التمرير مجددًا.
                if (centeredValue != latestSelectedValue) {
                    // نُسجّل القيمة المُرسَلة فورًا وقبل استدعاء onValueChange، حتى
                    // إذا أعاد المستدعي نفس الرقم كمعامل value في إعادة التركيب
                    // التالية مباشرة، يتطابق مع lastReportedValue فلا تُقاطَع حركة
                    // العجلة بأي محاولة تصحيح غير ضرورية.
                    lastReportedValue = centeredValue
                    latestOnChange(centeredValue)
                }
            }
    }

    Box(modifier = modifier.height(124.dp), contentAlignment = Alignment.Center) {
        Surface(
            color = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.55f),
            shape = RoundedCornerShape(10.dp),
            modifier = Modifier.fillMaxWidth().height(40.dp),
        ) {}
        LazyColumn(
            state = state,
            flingBehavior = snap,
            contentPadding = PaddingValues(vertical = 42.dp),
            modifier = Modifier.fillMaxWidth().height(124.dp),
        ) {
            itemsIndexed(values, key = { _, item -> item }) { index, item ->
                val selected = item == safeValue
                Text(
                    text = labels.getOrElse(index) { item.toString() },
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(40.dp)
                        .clickable {
                            if (item != latestSelectedValue) {
                                lastReportedValue = item
                                latestOnChange(item)
                            }
                        }
                        .padding(vertical = 7.dp),
                    textAlign = TextAlign.Center,
                    style = MaterialTheme.typography.bodyLarge.copy(
                        fontSize = if (selected) 18.sp else 16.sp,
                        fontWeight = FontWeight.Bold,
                    ),
                    color = if (selected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1,
                )
            }
        }
    }
}
