package com.josephlawyer.app.library.quran.ui.theme

import androidx.compose.ui.graphics.Color
import com.josephlawyer.app.core.ui.theme.DarkBg
import com.josephlawyer.app.core.ui.theme.DarkOnSurface
import com.josephlawyer.app.core.ui.theme.DarkSurface
import com.josephlawyer.app.core.ui.theme.DarkSurfaceVariant
import com.josephlawyer.app.core.ui.theme.ErrorRed
import com.josephlawyer.app.core.ui.theme.ErrorRedDark
import com.josephlawyer.app.core.ui.theme.GoldContainer as CoreGoldContainer
import com.josephlawyer.app.core.ui.theme.GoldDarkSecondary
import com.josephlawyer.app.core.ui.theme.GoldSecondary
import com.josephlawyer.app.core.ui.theme.LightBg
import com.josephlawyer.app.core.ui.theme.LightOnSurface
import com.josephlawyer.app.core.ui.theme.LightSurface
import com.josephlawyer.app.core.ui.theme.LightSurfaceVariant
import com.josephlawyer.app.core.ui.theme.NavyDarkPrimary
import com.josephlawyer.app.core.ui.theme.NavyPrimary
import com.josephlawyer.app.core.ui.theme.NavyPrimaryContainer

// إصلاح 4: نظام تصميم موحّد — لوحة قسم القرآن تُشتق من رموز core/ui/theme (المصدر
// الوحيد للوحة الكحلي/الذهبي) بدل تكرار القيم السداسية. القيم مطابقة تمامًا للسابق.
val Navy = NavyPrimary                 // الكحلي الأساسي
val NavyDeep = Color(0xFF0E1E36)       // كحلي داكن للخلفيات العميقة
val NavyContainer = NavyPrimaryContainer // حاوية كحلية فاتحة (الوضع الفاتح)
val NavyBright = NavyDarkPrimary       // كحلي مضيء (الوضع الداكن)

val Gold = GoldSecondary               // الذهبي الثانوي
val GoldDeep = Color(0xFF8C6D2A)       // ذهبي داكن
val GoldBright = GoldDarkSecondary     // ذهبي مضيء (الوضع الداكن)
val GoldContainer = CoreGoldContainer  // حاوية ذهبية فاتحة

// درجات الورق (الوضع الفاتح)
val Paper = LightBg
val PaperWarm = LightSurfaceVariant
val PaperCard = LightSurface
val Ink = LightOnSurface
val InkMuted = Color(0xFF44474E)

// درجات الليل (الوضع الداكن)
val Night = DarkBg
val NightSurface = DarkSurface
val NightCard = DarkSurfaceVariant
val NightInk = DarkOnSurface
val NightMuted = Color(0xFFB7AFA0)

// ألوان الخطأ/السجدة
val SajdaRed = ErrorRed
val SajdaSoft = ErrorRedDark
