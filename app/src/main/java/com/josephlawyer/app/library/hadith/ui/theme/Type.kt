package com.josephlawyer.app.library.hadith.ui.theme

import androidx.compose.ui.text.font.Font
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import com.josephlawyer.app.R

/**
 * خط النسخ المستخدم في عرض نصوص الأحاديث.
 * نُقل إلى هذا الملف بعد دمج ثيم صفحة الأحاديث مع الثيم الرئيسي
 * (core/ui/theme/Theme.kt)، مع بقاء اسم الحزمة نفسه فلا يتغيّر أي استيراد.
 */
val AmiriFont = FontFamily(
    Font(R.font.dtnaskh0, FontWeight.Normal)
)
