package com.josephlawyer.app.library.quran.ui.screens

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.PlayArrow
import androidx.compose.material.icons.outlined.Search
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import com.josephlawyer.app.R
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.josephlawyer.app.library.quran.data.ArabicText
import com.josephlawyer.app.library.quran.data.Surah
import com.josephlawyer.app.library.quran.ui.components.OctagonAyahBadge
import com.josephlawyer.app.library.quran.ui.theme.AmiriFont
import com.josephlawyer.app.library.quran.ui.theme.Gold

@Composable
fun SurahListScreen(
    surahs: List<Surah>,
    onOpen: (Int) -> Unit,
    onPlay: (Int) -> Unit,
) {
    var query by remember { mutableStateOf("") }
    var filter by remember { mutableStateOf(0) } // 0 all, 1 makki, 2 madani
    val filtered = remember(query, filter, surahs) {
        val q = ArabicText.normalize(query)
        surahs.filter { s ->
            val placeOk = when (filter) {
                1 -> s.isMakki
                2 -> !s.isMakki
                else -> true
            }
            if (!placeOk) return@filter false
            if (q.isBlank()) true
            else ArabicText.normalize(s.nameAr).contains(q) ||
                s.nameEn.contains(query, true) ||
                s.transliteration.contains(query, true) ||
                s.number.toString() == query.trim()
        }
    }
    Column(Modifier.fillMaxSize()) {
        Text(
            stringResource(R.string.quran_surahs),
            style = MaterialTheme.typography.headlineSmall,
            modifier = Modifier.padding(horizontal = 20.dp, vertical = 12.dp),
        )
        OutlinedTextField(
            value = query,
            onValueChange = { query = it },
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp),
            placeholder = { Text(stringResource(R.string.quran_search_surah_hint)) },
            leadingIcon = { Icon(Icons.Outlined.Search, contentDescription = null) },
            singleLine = true,
            shape = RoundedCornerShape(16.dp),
        )
        Row(
            modifier = Modifier.padding(horizontal = 16.dp, vertical = 8.dp),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            FilterChip(selected = filter == 0, onClick = { filter = 0 }, label = { Text(stringResource(R.string.quran_all)) })
            FilterChip(selected = filter == 1, onClick = { filter = 1 }, label = { Text(stringResource(R.string.quran_makki)) })
            FilterChip(selected = filter == 2, onClick = { filter = 2 }, label = { Text(stringResource(R.string.quran_madani)) })
        }
        if (filtered.isEmpty()) {
            Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                Text(stringResource(R.string.quran_no_results), color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
        } else {
            LazyColumn(
                contentPadding = PaddingValues(bottom = 16.dp),
            ) {
                items(filtered, key = { it.number }) { surah ->
                    SurahRow(surah, onOpen, onPlay)
                }
            }
        }
    }
}

@Composable
private fun SurahRow(surah: Surah, onOpen: (Int) -> Unit, onPlay: (Int) -> Unit) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clickable { onOpen(surah.number) }
            .padding(horizontal = 16.dp, vertical = 10.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        OctagonAyahBadge(surah.number, size = 42.dp, fill = MaterialTheme.colorScheme.primaryContainer, stroke = Gold)
        Spacer(Modifier.width(12.dp))
        Column(Modifier.weight(1f)) {
            Text(surah.nameAr, fontSize = 22.sp, fontWeight = FontWeight.Bold)
            Text(
                stringResource(R.string.quran_ayah_count, surah.transliteration, surah.revelationAr, ArabicText.toEastern(surah.versesCount)),
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
        IconButton(onClick = { onPlay(surah.number) }) {
            Icon(Icons.Outlined.PlayArrow, contentDescription = stringResource(R.string.quran_play_cd), tint = MaterialTheme.colorScheme.primary)
        }
    }
}
