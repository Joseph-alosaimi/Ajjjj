package com.josephlawyer.app.library.hadith.ui.theme

import androidx.compose.ui.graphics.Color
import com.josephlawyer.app.core.ui.theme.DarkBg as CoreDarkBg
import com.josephlawyer.app.core.ui.theme.DarkSurface as CoreDarkSurface
import com.josephlawyer.app.core.ui.theme.GoldSecondary
import com.josephlawyer.app.core.ui.theme.LightBg as CoreLightBg
import com.josephlawyer.app.core.ui.theme.LightSurface as CoreLightSurface
import com.josephlawyer.app.core.ui.theme.NavyPrimary
import com.josephlawyer.app.core.ui.theme.NavyPrimaryContainer
import com.josephlawyer.app.core.ui.theme.TealContainer
import com.josephlawyer.app.core.ui.theme.TealDarkContainer
import com.josephlawyer.app.core.ui.theme.TealTertiary

// إصلاح 4: نظام تصميم موحّد — ألوان الحديث تُشتق من رموز core/ui/theme (المصدر
// الوحيد للوحة Navy/Gold/Teal) بدل تكرار القيم السداسية نفسها. القيم مطابقة تمامًا
// للسابق فلا يتغيّر أي مظهر.
val PrimaryBlue = NavyPrimary                 // NavyPrimary
val PrimaryLight = NavyPrimaryContainer
val PrimaryDark = Color(0xFF0E1E36)

val SecondaryTeal = TealTertiary              // TealTertiary
val SecondaryLight = TealContainer
val SecondaryDark = TealDarkContainer

val AccentAmber = GoldSecondary               // GoldSecondary

// Light Theme Backgrounds
val LightBg = CoreLightBg
val LightSurface = CoreLightSurface
val LightCard = CoreLightSurface

// Dark Theme Colors
val DarkBg = CoreDarkBg
val DarkSurface = CoreDarkSurface
val DarkCard = CoreDarkSurface

// Grade Colors
val GradeSahih = Color(0xFF2E7D32)
val GradeHasan = Color(0xFF1565C0)
val GradeDaif = Color(0xFFC62828)
val GradeMutafeq = Color(0xFF6A1B9A)
