package com.josephlawyer.app.core.ui.theme
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Typography
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.SideEffect
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.unit.LayoutDirection
import androidx.core.view.WindowCompat
import com.josephlawyer.app.core.util.SessionLocale

private val DarkColorScheme = darkColorScheme(
    primary = NavyDarkPrimary,
    onPrimary = Color(0xFF0E2348),
    primaryContainer = NavyDarkContainer,
    onPrimaryContainer = NavyDarkPrimary,
    secondary = GoldDarkSecondary,
    onSecondary = DarkBg,
    secondaryContainer = GoldDarkContainer,
    onSecondaryContainer = GoldDarkSecondary,
    tertiary = TealDarkTertiary,
    tertiaryContainer = TealDarkContainer,
    background = DarkBg,
    onBackground = DarkOnSurface,
    surface = DarkSurface,
    onSurface = DarkOnSurface,
    surfaceVariant = DarkSurfaceVariant,
    surfaceContainerHigh = DarkSurface,
    // تحديد درجات surfaceContainer صراحةً يمنع وراثة الدرجات البنفسجية/الوردية
    // الافتراضية من Material 3 في القوائم المنسدلة (ExposedDropdownMenu) ونوافذ
    // الفرز والترتيب وقوائم ربط التنبيه/العمل الإداري بقضية.
    surfaceContainerLowest = Color(0xFF0C0F13),
    surfaceContainerLow = Color(0xFF14181F),
    surfaceContainer = Color(0xFF1B2028),
    surfaceContainerHighest = DarkSurfaceVariant,
    surfaceTint = Color(0xFF181C23),
    onSurfaceVariant = DarkOnSurface,
    error = ErrorRedDark,
)

private val LightColorScheme = lightColorScheme(
    primary = NavyPrimary,
    onPrimary = LightSurface,
    primaryContainer = NavyPrimaryContainer,
    onPrimaryContainer = NavyPrimary,
    secondary = GoldSecondary,
    onSecondary = LightSurface,
    secondaryContainer = GoldContainer,
    onSecondaryContainer = Color(0xFF4A3A00),
    tertiary = TealTertiary,
    tertiaryContainer = TealContainer,
    background = LightBg,
    onBackground = LightOnSurface,
    surface = LightSurface,
    onSurface = LightOnSurface,
    surfaceVariant = LightSurfaceVariant,
    // اللون الافتراضي لخلفيات AlertDialog وDatePickerDialog في الوضع الفاتح.
    // تحديده صراحة يمنع وراثة أبيض الزنك الافتراضي (#ECE6F0) من Material 3.
    surfaceContainerHigh = LightSurface,
    // تحديد بقية درجات surfaceContainer يمنع الخلفيات الوردية/البنفسجية الافتراضية
    // (#F3EDF7) في القوائم المنسدلة: نوافذ الترتيب والفرز في تبويبي القضايا
    // والموكلين، وقائمة ربط التنبيه أو العمل الإداري بقضية.
    surfaceContainerLowest = Color(0xFFFFFFFF),
    surfaceContainerLow = Color(0xFFF7F8FB),
    surfaceContainer = Color(0xFFF1F3F8),
    surfaceContainerHighest = LightSurfaceVariant,
    surfaceTint = Color(0xFFFFFFFF),
    onSurfaceVariant = Color(0xFF44474E),
    error = ErrorRed,
)

/**
 * === دمج الثيمات الفرعية مع الثيم الرئيسي ===
 * كانت صفحات «الملاحظات» و«القرآن الكريم» و«الأحاديث» تملك كل واحدة منها ثيمًا
 * مستقلًا بلوحة ألوان خاصة (QuranAppTheme / HadithAppTheme / MyApplicationTheme)،
 * فكان مظهر التطبيق يتبدّل بين الصفحات. الآن أصبح [AjnedhAppTheme] هو الثيم
 * الوحيد لكل صفحات التطبيق، مع الحفاظ الكامل على كل خصائص الثيمات الفرعية:
 *
 * - [themeMode]: خيار المظهر المحفوظ في صفحتي القرآن والحديث («light»/«dark»/«system»).
 * - [typography]: خطوط مخصّصة لصفحة القرآن (QuranTypography) دون التأثير على غيرها.
 * - [blackStatusBar]: شريط إشعارات أسود بأيقونات بيضاء كما كان في صفحتي القرآن والحديث.
 */
@Composable
fun AjnedhAppTheme(
    darkTheme: Boolean = isSystemInDarkTheme(),
    dynamicColor: Boolean = false,
    themeMode: String? = null,
    typography: Typography? = null,
    blackStatusBar: Boolean = false,
    content: @Composable () -> Unit,
) {
    val systemDark = isSystemInDarkTheme()
    val useDark = when (themeMode?.lowercase()) {
        null -> darkTheme
        "light", "parchment" -> false
        "dark" -> true
        else -> systemDark
    }
    val colorScheme = if (useDark) DarkColorScheme else LightColorScheme
    val direction = if (SessionLocale.currentTag() == "ar") LayoutDirection.Rtl else LayoutDirection.Ltr

    // شريط إشعارات أسود بخط وأيقونات بيضاء (منقول كما هو من ثيمَي القرآن والحديث)
    val view = LocalView.current
    if (blackStatusBar && !view.isInEditMode) {
        SideEffect {
            val context = view.context
            var window: android.view.Window? = null
            if (context is android.app.Activity) {
                window = context.window
            } else if (context is android.content.ContextWrapper) {
                var currentCtx: android.content.Context? = context
                while (currentCtx is android.content.ContextWrapper) {
                    if (currentCtx is android.app.Activity) {
                        window = currentCtx.window
                        break
                    }
                    currentCtx = currentCtx.baseContext
                }
            }
            if (window != null) {
                window.statusBarColor = android.graphics.Color.BLACK
                WindowCompat.getInsetsController(window, view).isAppearanceLightStatusBars = false
            }
        }
    }

    CompositionLocalProvider(LocalLayoutDirection provides direction) {
        if (typography != null) {
            MaterialTheme(
                colorScheme = colorScheme,
                typography = typography,
                content = content,
            )
        } else {
            MaterialTheme(
                colorScheme = colorScheme,
                content = content,
            )
        }
    }
}
