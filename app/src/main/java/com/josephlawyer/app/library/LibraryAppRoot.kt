package com.josephlawyer.app.library

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.togetherWith
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.platform.LocalContext
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import com.josephlawyer.app.core.ui.theme.AjnedhAppTheme
import com.josephlawyer.app.library.data.AppPreferences
import com.josephlawyer.app.library.hadith.HadithMainApp
import com.josephlawyer.app.library.hadith.viewmodel.HadithViewModel
import com.josephlawyer.app.library.quran.QuranMainApp
import com.josephlawyer.app.library.quran.ui.theme.QuranTypography
import com.josephlawyer.app.library.quran.viewmodel.PlayerViewModel
import com.josephlawyer.app.library.quran.viewmodel.QuranViewModel

const val EXTRA_SECTION = "com.josephlawyer.app.library.EXTRA_SECTION"
const val SECTION_QURAN = "quran"
const val SECTION_HADITH = "hadith"

enum class Section { Quran, Hadith }

/**
 * === الجذر المُركَّب لقسمَي القرآن الكريم والأحاديث النبوية ===
 *
 * يُفتح داخل NavHost الرئيسي (إصلاح 1.2)؛ لم يعد هناك نشاط مستقل للمكتبة، ولهذا
 * أُعيدت تسمية الملف من MainActivity.kt إلى LibraryAppRoot.kt ليطابق محتواه الفعلي
 * (دالة [AppRoot] القابلة للتركيب) بدل اسم صنف نشاط لم يعد موجودًا.
 */
@Composable
fun AppRoot(initialSection: Section = Section.Quran, onExit: () -> Unit = {}) {
    var section by rememberSaveable { mutableStateOf(initialSection) }
    val context = LocalContext.current
    val appPrefs = remember { AppPreferences.get(context) }
    val themeMode by appPrefs.themeMode.collectAsStateWithLifecycle(initialValue = "system")

    AnimatedContent(
        targetState = section,
        transitionSpec = { fadeIn() togetherWith fadeOut() },
        label = "section",
    ) { target ->
        when (target) {
            Section.Quran -> {
                val quranVm: QuranViewModel = viewModel()
                val playerVm: PlayerViewModel = viewModel()
                // دمج الثيمات: صفحة القرآن الكريم تستخدم الثيم الرئيسي نفسه
                // مع الاحتفاظ بخطوط المصحف وشريط الإشعارات الأسود كما كانا.
                AjnedhAppTheme(
                    themeMode = themeMode,
                    typography = QuranTypography,
                    blackStatusBar = true,
                ) {
                    QuranMainApp(
                        quranVm = quranVm,
                        playerVm = playerVm,
                        onClose = onExit,
                    )
                }
            }

            Section.Hadith -> {
                val hadithVm: HadithViewModel = viewModel()
                // دمج الثيمات: صفحة الأحاديث تستخدم الثيم الرئيسي نفسه
                // مع الاحتفاظ بشريط الإشعارات الأسود كما كان.
                AjnedhAppTheme(
                    themeMode = themeMode,
                    blackStatusBar = true,
                ) {
                    HadithMainApp(
                        viewModel = hadithVm,
                        onClose = onExit,
                    )
                }
            }
        }
    }
}
