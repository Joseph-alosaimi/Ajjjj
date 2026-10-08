package com.josephlawyer.app.library

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.AutoStories
import androidx.compose.material.icons.filled.Balance
import androidx.compose.material.icons.filled.LocalLibrary
import androidx.compose.material.icons.filled.MenuBook
import androidx.compose.material.icons.filled.Mosque
import androidx.compose.material.icons.filled.RateReview
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp

@Composable
fun LibraryHubScreen(
    onOpenQuran: () -> Unit,
    onOpenHadith: () -> Unit,
    onOpenEncyclopedia: () -> Unit,
    onOpenAlraaya: () -> Unit,
    onOpenSanhoury: () -> Unit,
    onOpenTaaliq: () -> Unit,
) {
    val items = listOf(
        Triple("القرآن الكريم", "قراءة المصحف والاستماع والتحميل", Icons.Default.Mosque to onOpenQuran),
        Triple("الأحاديث النبوية", "كتب الحديث والبحث والمفضلة", Icons.Default.AutoStories to onOpenHadith),
        Triple("الموسوعة القانونية", "القوانين اليمنية والقواعد القضائية", Icons.Default.MenuBook to onOpenEncyclopedia),
        Triple("موسوعة الراية", "شروح القوانين المصرية", Icons.Default.Balance to onOpenAlraaya),
        Triple("السنهوري", "الوسيط في شرح القانون المدني", Icons.Default.AutoStories to onOpenSanhoury),
        Triple("التعاليق", "التعاليق على النصوص القانونية", Icons.Default.RateReview to onOpenTaaliq),
    )
    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        item {
            Card(
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.primaryContainer),
                modifier = Modifier.fillMaxWidth(),
            ) {
                Row(Modifier.padding(16.dp), verticalAlignment = Alignment.CenterVertically) {
                    Icon(Icons.Default.LocalLibrary, null, tint = MaterialTheme.colorScheme.onPrimaryContainer, modifier = Modifier.size(36.dp))
                    Spacer(Modifier.size(12.dp))
                    Column {
                        Text("المكتبة", style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Bold, color = MaterialTheme.colorScheme.onPrimaryContainer)
                        Text("ملخص أقسام المكتبة — اختر قسمًا للمتابعة", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onPrimaryContainer.copy(alpha = 0.85f))
                    }
                }
            }
        }
        items.forEach { (title, subtitle, iconAction) ->
            val (icon, action) = iconAction
            item {
                Card(
                    onClick = action,
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                    modifier = Modifier.fillMaxWidth(),
                    elevation = CardDefaults.cardElevation(defaultElevation = 2.dp),
                ) {
                    Row(Modifier.padding(16.dp), verticalAlignment = Alignment.CenterVertically) {
                        Icon(icon, null, tint = MaterialTheme.colorScheme.primary, modifier = Modifier.size(28.dp))
                        Spacer(Modifier.size(12.dp))
                        Column(Modifier.weight(1f)) {
                            Text(title, style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
                            Text(subtitle, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        }
                    }
                }
            }
        }
        item { Spacer(Modifier.height(48.dp)) }
    }
}
