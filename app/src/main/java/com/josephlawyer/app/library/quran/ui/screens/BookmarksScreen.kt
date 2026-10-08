package com.josephlawyer.app.library.quran.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.BookmarkAdded
import androidx.compose.material.icons.outlined.BookmarkBorder
import androidx.compose.material.icons.outlined.Delete
import androidx.compose.material.icons.outlined.DeleteSweep
import androidx.compose.material.icons.outlined.EditNote
import androidx.compose.material.icons.outlined.Headphones
import androidx.compose.material.icons.outlined.Person
import androidx.compose.material.icons.outlined.PlayCircle
import androidx.compose.material.icons.outlined.MenuBook
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.PrimaryTabRow
import androidx.compose.material3.Surface
import androidx.compose.material3.Tab
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.josephlawyer.app.library.quran.data.ArabicText
import com.josephlawyer.app.library.quran.data.Bookmark
import com.josephlawyer.app.library.quran.data.FavoriteRecitation
import com.josephlawyer.app.library.quran.data.Reciter
import com.josephlawyer.app.library.quran.data.ReciterCatalog
import com.josephlawyer.app.library.quran.data.SavedReadingPosition
import com.josephlawyer.app.library.quran.data.Verse
import com.josephlawyer.app.library.quran.ui.theme.AmiriFont
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun BookmarksScreen(
    bookmarks: List<Bookmark>,
    savedReadingPositions: List<SavedReadingPosition> = emptyList(),
    favRecitations: List<FavoriteRecitation> = emptyList(),
    favReciterIds: Set<Int> = emptySet(),
    reciters: List<Reciter> = emptyList(),
    surahNameOf: (Int) -> String = { "" },
    onPlayRecitation: (reciterId: Int, surah: Int) -> Unit = { _, _ -> },
    onRemoveRecitation: (reciterId: Int, surah: Int) -> Unit = { _, _ -> },
    onSelectReciter: (reciterId: Int) -> Unit = {},
    onRemoveFavReciter: (reciterId: Int) -> Unit = {},
    onOpen: (Int, Int) -> Unit,
    onOpenPage: ((page: Int, surah: Int, ayah: Int) -> Unit)? = null,
    onRemove: (Bookmark) -> Unit,
    onRemoveSavedPosition: (String) -> Unit = {},
    onClearSavedPositions: () -> Unit = {},
    onClearBookmarks: () -> Unit = {},
    onClearRecitations: () -> Unit = {},
    onClearFavReciters: () -> Unit = {},
    onUpdateNote: (Bookmark, String) -> Unit,
) {
    var selectedTab by remember { mutableIntStateOf(if (savedReadingPositions.isNotEmpty()) 0 else if (bookmarks.isNotEmpty()) 1 else 0) }
    var deletingBookmark by remember { mutableStateOf<Bookmark?>(null) }
    var deletingPosition by remember { mutableStateOf<SavedReadingPosition?>(null) }
    // حوار «مسح كل المحفوظات» — خاص بالتبويب الظاهر فقط ولا يمسّ بقية التبويبات
    var clearTabTarget by remember { mutableStateOf<Int?>(null) }
    var editingBookmark by remember { mutableStateOf<Bookmark?>(null) }
    var deletingRecitation by remember { mutableStateOf<FavoriteRecitation?>(null) }
    var deletingReciterId by remember { mutableStateOf<Int?>(null) }
    val reciterNameOf: (Int) -> String = { id ->
        reciters.firstOrNull { it.id == id }?.nameAr ?: ReciterCatalog.byId[id]?.nameAr ?: "قارئ $id"
    }
    val reciterRewayaOf: (Int) -> String = { id ->
        reciters.firstOrNull { it.id == id }?.rewayaAr ?: ReciterCatalog.byId[id]?.rewayaAr ?: ""
    }

    val dateFormat = remember { SimpleDateFormat("yyyy/MM/dd - hh:mm a", Locale("ar")) }

    Column(Modifier.fillMaxSize()) {
        // العنوان العلوي
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 20.dp, vertical = 12.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween,
        ) {
            Text(
                text = "المحفوظات والصفحات",
                style = MaterialTheme.typography.headlineSmall,
                fontWeight = FontWeight.Bold,
            )

            // زر «مسح كل المحفوظات» — يعمل على محفوظات التبويب الحالي وحده
            val tabCount = when (selectedTab) {
                0 -> savedReadingPositions.size
                1 -> bookmarks.size
                2 -> favRecitations.size
                else -> favReciterIds.size
            }
            if (tabCount > 0) {
                TextButton(onClick = { clearTabTarget = selectedTab }) {
                    Icon(
                        Icons.Outlined.DeleteSweep,
                        contentDescription = null,
                        modifier = Modifier.size(18.dp),
                        tint = MaterialTheme.colorScheme.error,
                    )
                    Spacer(Modifier.width(4.dp))
                    Text(
                        when (selectedTab) {
                            0 -> "مسح كل الصفحات"
                            1 -> "مسح كل الآيات"
                            2 -> "مسح كل التلاوات"
                            else -> "مسح كل القراء"
                        },
                        color = MaterialTheme.colorScheme.error,
                        style = MaterialTheme.typography.labelMedium,
                    )
                }
            }
        }

        // شريط التبويب: الصفحات / الآيات / التلاوات / القراء (بنفس التنسيق: أيقونة فوق النص)
        PrimaryTabRow(
            selectedTabIndex = selectedTab,
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp, vertical = 4.dp),
        ) {
            BookmarkTab(
                selected = selectedTab == 0,
                onClick = { selectedTab = 0 },
                label = "الصفحات (${ArabicText.toEastern(savedReadingPositions.size)})",
                icon = Icons.Outlined.BookmarkAdded,
            )
            BookmarkTab(
                selected = selectedTab == 1,
                onClick = { selectedTab = 1 },
                label = "الآيات (${ArabicText.toEastern(bookmarks.size)})",
                icon = Icons.Outlined.BookmarkBorder,
            )
            BookmarkTab(
                selected = selectedTab == 2,
                onClick = { selectedTab = 2 },
                label = "التلاوات (${ArabicText.toEastern(favRecitations.size)})",
                icon = Icons.Outlined.Headphones,
            )
            BookmarkTab(
                selected = selectedTab == 3,
                onClick = { selectedTab = 3 },
                label = "القراء (${ArabicText.toEastern(favReciterIds.size)})",
                icon = Icons.Outlined.Person,
            )
        }

        Spacer(Modifier.height(8.dp))

        // محتوى التبويب المختار
        when (selectedTab) {
            0 -> {
                // تبويب الصفحات المحفوظة
                if (savedReadingPositions.isEmpty()) {
                    Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                        Column(horizontalAlignment = Alignment.CenterHorizontally, modifier = Modifier.padding(24.dp)) {
                            Icon(
                                Icons.Outlined.BookmarkAdded,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.outline,
                                modifier = Modifier.size(56.dp).padding(8.dp),
                            )
                            Text(
                                "لا توجد صفحات محفوظة بعد",
                                style = MaterialTheme.typography.titleMedium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                            Spacer(Modifier.height(6.dp))
                            Text(
                                "اضغط على زر «حفظ الصفحة» العائم في صفحة قارئ القرآن لإضافة الصفحة إلى قائمتك هنا.",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        }
                    }
                } else {
                    LazyColumn(
                        contentPadding = PaddingValues(horizontal = 16.dp, vertical = 8.dp),
                        verticalArrangement = Arrangement.spacedBy(10.dp),
                    ) {
                        items(savedReadingPositions, key = { "pos_${it.id.ifBlank { it.page.toString() }}" }) { pos ->
                            Surface(
                                shape = RoundedCornerShape(18.dp),
                                color = MaterialTheme.colorScheme.surface,
                                tonalElevation = 2.dp,
                            ) {
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .clickable {
                                            if (onOpenPage != null) {
                                                onOpenPage(pos.page, pos.surahNumber, pos.ayah)
                                            } else {
                                                onOpen(pos.surahNumber, pos.ayah)
                                            }
                                        }
                                        .padding(14.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                ) {
                                    // شارة رقم الصفحة
                                    Box(
                                        modifier = Modifier
                                            .size(48.dp)
                                            .clip(RoundedCornerShape(14.dp))
                                            .background(MaterialTheme.colorScheme.primaryContainer),
                                        contentAlignment = Alignment.Center,
                                    ) {
                                        Text(
                                            ArabicText.toEastern(pos.page),
                                            color = MaterialTheme.colorScheme.primary,
                                            fontWeight = FontWeight.Bold,
                                            style = MaterialTheme.typography.titleLarge,
                                        )
                                    }

                                    Spacer(Modifier.width(14.dp))

                                    Column(Modifier.weight(1f)) {
                                        Text(
                                            "صفحة ${ArabicText.toEastern(pos.page)}  •  سورة ${pos.surahNameAr}",
                                            style = MaterialTheme.typography.titleMedium,
                                            fontWeight = FontWeight.Bold,
                                            color = MaterialTheme.colorScheme.onSurface,
                                        )
                                        Spacer(Modifier.height(4.dp))
                                        Text(
                                            "آية ${ArabicText.toEastern(pos.ayah)}  •  الجزء ${ArabicText.toEastern(pos.juz)}",
                                            style = MaterialTheme.typography.bodyMedium,
                                            color = MaterialTheme.colorScheme.primary,
                                        )
                                        if (pos.savedAt > 0L) {
                                            Spacer(Modifier.height(4.dp))
                                            Text(
                                                dateFormat.format(Date(pos.savedAt)),
                                                style = MaterialTheme.typography.labelSmall,
                                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                            )
                                        }
                                    }

                                    IconButton(
                                        onClick = { deletingPosition = pos },
                                    ) {
                                        Icon(
                                            Icons.Outlined.Delete,
                                            contentDescription = "حذف الصفحة",
                                            tint = MaterialTheme.colorScheme.error,
                                        )
                                    }
                                }
                            }
                        }
                    }
                }
            }

            1 -> {
                // تبويب الآيات المحفوظة
                if (bookmarks.isEmpty()) {
                    Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                        Column(horizontalAlignment = Alignment.CenterHorizontally, modifier = Modifier.padding(24.dp)) {
                            Icon(
                                Icons.Outlined.BookmarkBorder,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.outline,
                                modifier = Modifier.size(56.dp).padding(8.dp),
                            )
                            Text(
                                "لا توجد آيات محفوظة بعد",
                                style = MaterialTheme.typography.titleMedium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                            Spacer(Modifier.height(6.dp))
                            Text(
                                "اضغط مطولاً على أي آية في القرآن لإضافتها إلى المفضلة مع كتابة ملاحظتك الخاصة.",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        }
                    }
                } else {
                    LazyColumn(
                        contentPadding = PaddingValues(horizontal = 16.dp, vertical = 8.dp),
                        verticalArrangement = Arrangement.spacedBy(10.dp),
                    ) {
                        items(bookmarks, key = { "${it.surahNumber}:${it.ayah}:${it.addedAt}" }) { b ->
                            Surface(
                                shape = RoundedCornerShape(18.dp),
                                color = MaterialTheme.colorScheme.surface,
                                tonalElevation = 1.dp,
                            ) {
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .clickable { onOpen(b.surahNumber, b.ayah) }
                                        .padding(14.dp),
                                    verticalAlignment = Alignment.Top,
                                ) {
                                    Column(Modifier.weight(1f)) {
                                        Text(
                                            "سورة ${b.surahNameAr}  •  آية ${ArabicText.toEastern(b.ayah)}",
                                            style = MaterialTheme.typography.labelLarge,
                                            color = MaterialTheme.colorScheme.primary,
                                        )
                                        Spacer(Modifier.height(6.dp))
                                        Text(
                                            b.textAr,
                                            fontFamily = AmiriFont,
                                            fontSize = 20.sp,
                                            lineHeight = 34.sp,
                                            maxLines = 4,
                                            overflow = TextOverflow.Ellipsis,
                                        )
                                        if (b.note.isNotBlank()) {
                                            Spacer(Modifier.height(7.dp))
                                            Text(
                                                "ملاحظتي: ${b.note}",
                                                style = MaterialTheme.typography.bodySmall,
                                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                                maxLines = 2,
                                                overflow = TextOverflow.Ellipsis,
                                            )
                                        }
                                    }

                                    Row(verticalAlignment = Alignment.CenterVertically) {
                                        IconButton(onClick = { editingBookmark = b }) {
                                            Icon(
                                                Icons.Outlined.EditNote,
                                                contentDescription = "تعديل الملاحظة",
                                                tint = MaterialTheme.colorScheme.primary,
                                            )
                                        }
                                        IconButton(onClick = { deletingBookmark = b }) {
                                            Icon(
                                                Icons.Outlined.Delete,
                                                contentDescription = "حذف الآية",
                                                tint = MaterialTheme.colorScheme.error,
                                            )
                                        }
                                    }
                                }
                            }
                        }
                    }
                }
            }
            2 -> {
                // تبويب التلاوات المفضّلة (سورة بصوت قارئ)
                if (favRecitations.isEmpty()) {
                    Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                        Column(horizontalAlignment = Alignment.CenterHorizontally, modifier = Modifier.padding(24.dp)) {
                            Icon(
                                Icons.Outlined.Headphones,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.outline,
                                modifier = Modifier.size(56.dp).padding(8.dp),
                            )
                            Text(
                                "لا توجد تلاوات مفضّلة بعد",
                                style = MaterialTheme.typography.titleMedium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                            Spacer(Modifier.height(6.dp))
                            Text(
                                "اضغط على زر «تفضيل» في مشغّل الصوت أو بجوار السورة في صفحة التنزيلات لإضافة تلاوة السورة بصوت القارئ هنا.",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        }
                    }
                } else {
                    LazyColumn(
                        contentPadding = PaddingValues(horizontal = 16.dp, vertical = 8.dp),
                        verticalArrangement = Arrangement.spacedBy(10.dp),
                    ) {
                        items(favRecitations, key = { "rec_${it.reciterId}_${it.surahNumber}" }) { fav ->
                            Surface(
                                shape = RoundedCornerShape(18.dp),
                                color = MaterialTheme.colorScheme.surface,
                                tonalElevation = 2.dp,
                            ) {
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .clickable { onPlayRecitation(fav.reciterId, fav.surahNumber) }
                                        .padding(14.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                ) {
                                    Box(
                                        modifier = Modifier
                                            .size(48.dp)
                                            .clip(RoundedCornerShape(14.dp))
                                            .background(MaterialTheme.colorScheme.primaryContainer),
                                        contentAlignment = Alignment.Center,
                                    ) {
                                        Text(
                                            ArabicText.toEastern(fav.surahNumber),
                                            color = MaterialTheme.colorScheme.primary,
                                            fontWeight = FontWeight.Bold,
                                            style = MaterialTheme.typography.titleLarge,
                                        )
                                    }
                                    Spacer(Modifier.width(14.dp))
                                    Column(Modifier.weight(1f)) {
                                        Text(
                                            "سورة ${surahNameOf(fav.surahNumber)}",
                                            style = MaterialTheme.typography.titleMedium,
                                            fontWeight = FontWeight.Bold,
                                            color = MaterialTheme.colorScheme.onSurface,
                                        )
                                        Spacer(Modifier.height(4.dp))
                                        Text(
                                            reciterNameOf(fav.reciterId),
                                            style = MaterialTheme.typography.bodyMedium,
                                            color = MaterialTheme.colorScheme.primary,
                                        )
                                        if (fav.addedAt > 0L) {
                                            Spacer(Modifier.height(4.dp))
                                            Text(
                                                dateFormat.format(Date(fav.addedAt)),
                                                style = MaterialTheme.typography.labelSmall,
                                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                            )
                                        }
                                    }
                                    IconButton(onClick = { onPlayRecitation(fav.reciterId, fav.surahNumber) }) {
                                        Icon(
                                            Icons.Outlined.PlayCircle,
                                            contentDescription = "تشغيل التلاوة",
                                            tint = MaterialTheme.colorScheme.primary,
                                        )
                                    }
                                    IconButton(onClick = { deletingRecitation = fav }) {
                                        Icon(
                                            Icons.Outlined.Delete,
                                            contentDescription = "حذف التلاوة",
                                            tint = MaterialTheme.colorScheme.error,
                                        )
                                    }
                                }
                            }
                        }
                    }
                }
            }

            3 -> {
                // تبويب القراء المفضّلون — مرتّبون أبجدياً بحسب الاسم كبقية الواجهات
                val favList = favReciterIds.toList().sortedBy { reciterNameOf(it) }
                if (favList.isEmpty()) {
                    Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                        Column(horizontalAlignment = Alignment.CenterHorizontally, modifier = Modifier.padding(24.dp)) {
                            Icon(
                                Icons.Outlined.Person,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.outline,
                                modifier = Modifier.size(56.dp).padding(8.dp),
                            )
                            Text(
                                "لا يوجد قراء مفضّلون بعد",
                                style = MaterialTheme.typography.titleMedium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                            Spacer(Modifier.height(6.dp))
                            Text(
                                "اضغط على أيقونة القلب بجوار اسم القارئ في نافذة اختيار القارئ أو صفحة التنزيلات لإضافته هنا.",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        }
                    }
                } else {
                    LazyColumn(
                        contentPadding = PaddingValues(horizontal = 16.dp, vertical = 8.dp),
                        verticalArrangement = Arrangement.spacedBy(10.dp),
                    ) {
                        items(favList, key = { "favrec_$it" }) { rid ->
                            Surface(
                                shape = RoundedCornerShape(18.dp),
                                color = MaterialTheme.colorScheme.surface,
                                tonalElevation = 2.dp,
                            ) {
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .clickable { onSelectReciter(rid) }
                                        .padding(14.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                ) {
                                    Box(
                                        modifier = Modifier
                                            .size(48.dp)
                                            .clip(RoundedCornerShape(14.dp))
                                            .background(MaterialTheme.colorScheme.primaryContainer),
                                        contentAlignment = Alignment.Center,
                                    ) {
                                        Text(
                                            reciterNameOf(rid).firstOrNull()?.toString() ?: "ق",
                                            color = MaterialTheme.colorScheme.primary,
                                            fontWeight = FontWeight.Bold,
                                            style = MaterialTheme.typography.titleLarge,
                                        )
                                    }
                                    Spacer(Modifier.width(14.dp))
                                    Column(Modifier.weight(1f)) {
                                        Text(
                                            reciterNameOf(rid),
                                            style = MaterialTheme.typography.titleMedium,
                                            fontWeight = FontWeight.Bold,
                                            color = MaterialTheme.colorScheme.onSurface,
                                        )
                                        val rewaya = reciterRewayaOf(rid)
                                        if (rewaya.isNotBlank()) {
                                            Spacer(Modifier.height(4.dp))
                                            Text(
                                                rewaya,
                                                style = MaterialTheme.typography.bodyMedium,
                                                color = MaterialTheme.colorScheme.primary,
                                            )
                                        }
                                    }
                                    IconButton(onClick = { deletingReciterId = rid }) {
                                        Icon(
                                            Icons.Outlined.Delete,
                                            contentDescription = "إزالة القارئ من المفضلة",
                                            tint = MaterialTheme.colorScheme.error,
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

    // حوار حذف تلاوة مفضّلة
    deletingRecitation?.let { fav ->
        AlertDialog(
            onDismissRequest = { deletingRecitation = null },
            icon = { Icon(Icons.Outlined.Delete, contentDescription = null, tint = MaterialTheme.colorScheme.error) },
            title = { Text("حذف التلاوة المفضّلة؟") },
            text = { Text("سيتم إزالة سورة ${surahNameOf(fav.surahNumber)} بصوت ${reciterNameOf(fav.reciterId)} من التلاوات المفضّلة. لن يُحذف أي ملف صوتي.") },
            confirmButton = {
                TextButton(
                    onClick = {
                        onRemoveRecitation(fav.reciterId, fav.surahNumber)
                        deletingRecitation = null
                    },
                ) {
                    Text("حذف", color = MaterialTheme.colorScheme.error, fontWeight = FontWeight.Bold)
                }
            },
            dismissButton = {
                TextButton(onClick = { deletingRecitation = null }) { Text("إلغاء") }
            },
        )
    }

    // حوار إزالة قارئ من المفضلة
    deletingReciterId?.let { rid ->
        AlertDialog(
            onDismissRequest = { deletingReciterId = null },
            icon = { Icon(Icons.Outlined.Delete, contentDescription = null, tint = MaterialTheme.colorScheme.error) },
            title = { Text("إزالة القارئ من المفضلة؟") },
            text = { Text("سيتم إزالة ${reciterNameOf(rid)} من قائمة القراء المفضّلين. لن تُحذف تلاواته المنزّلة.") },
            confirmButton = {
                TextButton(
                    onClick = {
                        onRemoveFavReciter(rid)
                        deletingReciterId = null
                    },
                ) {
                    Text("إزالة", color = MaterialTheme.colorScheme.error, fontWeight = FontWeight.Bold)
                }
            },
            dismissButton = {
                TextButton(onClick = { deletingReciterId = null }) { Text("إلغاء") }
            },
        )
    }

    // حوار حذف صفحة محفوظة
    deletingPosition?.let { pos ->
        AlertDialog(
            onDismissRequest = { deletingPosition = null },
            icon = { Icon(Icons.Outlined.Delete, contentDescription = null, tint = MaterialTheme.colorScheme.error) },
            title = { Text("حذف الصفحة المحفوظة") },
            text = { Text("هل أنت متأكد من رغبتك في حذف صفحة ${ArabicText.toEastern(pos.page)} (سورة ${pos.surahNameAr}) من الصفحات المحفوظة؟") },
            confirmButton = {
                TextButton(
                    onClick = {
                        onRemoveSavedPosition(pos.id.ifBlank { pos.page.toString() })
                        deletingPosition = null
                    },
                ) {
                    Text("حذف", color = MaterialTheme.colorScheme.error, fontWeight = FontWeight.Bold)
                }
            },
            dismissButton = {
                TextButton(onClick = { deletingPosition = null }) {
                    Text("إلغاء")
                }
            },
        )
    }

    // حوار «مسح كل المحفوظات» الخاص بالتبويب الحالي — لا يمسّ محفوظات التبويبات الأخرى
    clearTabTarget?.let { tab ->
        val title = when (tab) {
            0 -> "مسح كل الصفحات المحفوظة؟"
            1 -> "مسح كل الآيات المحفوظة؟"
            2 -> "مسح كل التلاوات المفضّلة؟"
            else -> "مسح كل القراء المفضّلين؟"
        }
        val body = when (tab) {
            0 -> "سيتم إزالة ${ArabicText.toEastern(savedReadingPositions.size)} صفحة محفوظة من هذا التبويب فقط. لن تتأثر الآيات ولا التلاوات ولا القراء."
            1 -> "سيتم إزالة ${ArabicText.toEastern(bookmarks.size)} آية محفوظة مع ملاحظاتها من هذا التبويب فقط. لن تتأثر الصفحات ولا التلاوات ولا القراء."
            2 -> "سيتم إزالة ${ArabicText.toEastern(favRecitations.size)} تلاوة مفضّلة من هذا التبويب فقط. لن يُحذف أي ملف صوتي منزّل ولن تتأثر بقية المحفوظات."
            else -> "سيتم إزالة ${ArabicText.toEastern(favReciterIds.size)} قارئ من المفضلة في هذا التبويب فقط. لن تتأثر بقية المحفوظات ولا التلاوات المنزّلة."
        }
        AlertDialog(
            onDismissRequest = { clearTabTarget = null },
            icon = { Icon(Icons.Outlined.DeleteSweep, contentDescription = null, tint = MaterialTheme.colorScheme.error) },
            title = { Text(title) },
            text = { Text(body) },
            confirmButton = {
                TextButton(
                    onClick = {
                        when (tab) {
                            0 -> onClearSavedPositions()
                            1 -> onClearBookmarks()
                            2 -> onClearRecitations()
                            else -> onClearFavReciters()
                        }
                        clearTabTarget = null
                    },
                ) {
                    Text("مسح الكل", color = MaterialTheme.colorScheme.error, fontWeight = FontWeight.Bold)
                }
            },
            dismissButton = {
                TextButton(onClick = { clearTabTarget = null }) {
                    Text("إلغاء")
                }
            },
        )
    }

    // حوار حذف آية محفوظة
    deletingBookmark?.let { item ->
        AlertDialog(
            onDismissRequest = { deletingBookmark = null },
            icon = { Icon(Icons.Outlined.Delete, contentDescription = null, tint = MaterialTheme.colorScheme.error) },
            title = { Text("حذف المحفوظة؟") },
            text = { Text("سيتم حذف الآية المحفوظة وملاحظتها نهائيًا.") },
            confirmButton = {
                TextButton(
                    onClick = {
                        onRemove(item)
                        deletingBookmark = null
                    },
                ) {
                    Text("حذف", color = MaterialTheme.colorScheme.error, fontWeight = FontWeight.Bold)
                }
            },
            dismissButton = {
                TextButton(onClick = { deletingBookmark = null }) {
                    Text("إلغاء")
                }
            },
        )
    }

    // حوار كتابة وتعديل الملاحظة
    editingBookmark?.let { item ->
        var note by remember(item.addedAt) { mutableStateOf(item.note) }
        AlertDialog(
            onDismissRequest = { editingBookmark = null },
            title = { Text("ملاحظة على الآية") },
            text = {
                OutlinedTextField(
                    value = note,
                    onValueChange = { note = it },
                    label = { Text("اكتب ملاحظتك") },
                    modifier = Modifier.fillMaxWidth(),
                    minLines = 3,
                )
            },
            confirmButton = {
                TextButton(
                    onClick = {
                        onUpdateNote(item, note.trim())
                        editingBookmark = null
                    },
                ) {
                    Text("حفظ", fontWeight = FontWeight.Bold)
                }
            },
            dismissButton = {
                TextButton(onClick = { editingBookmark = null }) {
                    Text("إلغاء")
                }
            },
        )
    }
}

fun Bookmark.toVerse(): Verse = Verse(surahNumber, ayah, textAr, "", 0, 0, false)

/** تبويب محفوظات: أيقونة فوق نص مختصر لا ينكسر على سطرين (يناسب أربعة تبويبات). */
@Composable
private fun BookmarkTab(
    selected: Boolean,
    onClick: () -> Unit,
    label: String,
    icon: androidx.compose.ui.graphics.vector.ImageVector,
) {
    Tab(selected = selected, onClick = onClick) {
        Column(
            horizontalAlignment = Alignment.CenterHorizontally,
            modifier = Modifier.padding(horizontal = 2.dp, vertical = 8.dp),
        ) {
            Icon(icon, contentDescription = null)
            Spacer(Modifier.height(4.dp))
            Text(
                label,
                fontSize = 11.sp,
                fontWeight = if (selected) FontWeight.Bold else FontWeight.Normal,
                maxLines = 1,
                softWrap = false,
                overflow = TextOverflow.Visible,
            )
        }
    }
}
