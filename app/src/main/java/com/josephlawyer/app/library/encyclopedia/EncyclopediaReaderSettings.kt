package com.josephlawyer.app.library.encyclopedia
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.Remove
import androidx.compose.material.icons.filled.Tune
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.Font
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.TextUnit
import androidx.compose.ui.unit.dp
import com.josephlawyer.app.R

/** إعدادات مؤقتة لموسوعة القوانين والراية؛ لا تُكتب إلى القرص وتُمسح عند الخروج. */
enum class EncyclopediaFontChoice { DEFAULT, TIMES, DTNASKH, MANAL }

object EncyclopediaReaderSettings {
    var fontSize by mutableIntStateOf(16)
    var fontChoice by mutableStateOf(EncyclopediaFontChoice.DEFAULT)
    var textColor by mutableStateOf<Color?>(null)
    var cardBackgroundColor by mutableStateOf<Color?>(null)

    val textColors = listOf<Color?>(
        null, Color.Black, Color(0xFF263238), Color(0xFF3E2723),
        Color(0xFF0D3B66), Color(0xFF1B5E20), Color(0xFFF2F2F2),
    )
    val backgrounds = listOf<Color?>(
        null, Color.White, Color(0xFFFFF8E7), Color(0xFFF6EEDB),
        Color(0xFFEAF3E7), Color(0xFFEAF1FA), Color(0xFF15191F),
    )

    fun reset() {
        fontSize = 16
        fontChoice = EncyclopediaFontChoice.DEFAULT
        textColor = null
        cardBackgroundColor = null
    }
}

@Composable
private fun encyclopediaFontFamily(choice: EncyclopediaFontChoice): FontFamily? = when (choice) {
    EncyclopediaFontChoice.DEFAULT -> null
    EncyclopediaFontChoice.TIMES -> FontFamily(Font(R.font.times))
    EncyclopediaFontChoice.DTNASKH -> FontFamily(Font(R.font.dtnaskh0))
    EncyclopediaFontChoice.MANAL -> FontFamily(Font(R.font.manalblack))
}

private fun TextStyle.withReadingStyle(scale: Float, family: FontFamily?): TextStyle = copy(
    fontSize = fontSize * scale,
    lineHeight = if (lineHeight == TextUnit.Unspecified) lineHeight else lineHeight * scale,
    fontFamily = family ?: fontFamily,
)

/** يطبق الخيارات على شاشات الموسوعتين فقط بحسب المسار الحالي. */
@Composable
fun EncyclopediaReadingTheme(enabled: Boolean = true, content: @Composable () -> Unit) {
    if (!enabled) {
        content()
        return
    }
    val baseColors = MaterialTheme.colorScheme
    val baseTypography = MaterialTheme.typography
    val background = EncyclopediaReaderSettings.cardBackgroundColor ?: baseColors.surface
    val textColor = EncyclopediaReaderSettings.textColor
        ?: if (background.luminance() < 0.30f) Color(0xFFF2F2F2) else baseColors.onSurface
    val family = encyclopediaFontFamily(EncyclopediaReaderSettings.fontChoice)
    val scale = EncyclopediaReaderSettings.fontSize / 16f
    val typography = baseTypography.copy(
        bodySmall = baseTypography.bodySmall.withReadingStyle(scale, family),
        bodyMedium = baseTypography.bodyMedium.withReadingStyle(scale, family),
        bodyLarge = baseTypography.bodyLarge.withReadingStyle(scale, family),
        labelSmall = baseTypography.labelSmall.withReadingStyle(scale, family),
        labelMedium = baseTypography.labelMedium.withReadingStyle(scale, family),
        labelLarge = baseTypography.labelLarge.withReadingStyle(scale, family),
        titleSmall = baseTypography.titleSmall.withReadingStyle(scale, family),
        titleMedium = baseTypography.titleMedium.withReadingStyle(scale, family),
        titleLarge = baseTypography.titleLarge.withReadingStyle(scale, family),
        headlineSmall = baseTypography.headlineSmall.withReadingStyle(scale, family),
        headlineMedium = baseTypography.headlineMedium.withReadingStyle(scale, family),
    )
    val colors = baseColors.copy(
        surface = background,
        surfaceVariant = background,
        surfaceContainer = background,
        surfaceContainerLow = background,
        surfaceContainerHigh = background,
        onSurface = textColor,
        onSurfaceVariant = textColor.copy(alpha = 0.76f),
        onBackground = textColor,
    )
    MaterialTheme(colorScheme = colors, typography = typography, content = content)
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun EncyclopediaReaderSettingsSheet(onDismiss: () -> Unit) {
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState,
        containerColor = MaterialTheme.colorScheme.surface,
    ) {
        Column(
            Modifier.fillMaxWidth().heightIn(max = 650.dp).padding(horizontal = 20.dp).navigationBarsPadding(),
        ) {
            Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.padding(vertical = 6.dp)) {
                Icon(Icons.Default.Tune, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
                Spacer(Modifier.size(10.dp))
                Text(stringResource(R.string.encyclopedia_reader_settings_title), style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold, modifier = Modifier.weight(1f))
                TextButton(onClick = EncyclopediaReaderSettings::reset) { Text(stringResource(R.string.encyclopedia_reader_settings_reset)) }
            }
            HorizontalDivider()
            Row(Modifier.fillMaxWidth().padding(vertical = 12.dp), verticalAlignment = Alignment.CenterVertically) {
                Text(stringResource(R.string.encyclopedia_reader_font_size), modifier = Modifier.weight(1f), fontWeight = FontWeight.Bold)
                Surface(shape = RoundedCornerShape(50), color = MaterialTheme.colorScheme.surfaceVariant) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        IconButton(onClick = { EncyclopediaReaderSettings.fontSize = (EncyclopediaReaderSettings.fontSize - 1).coerceAtLeast(13) }) { Icon(Icons.Default.Remove, null) }
                        Text("${EncyclopediaReaderSettings.fontSize}sp", fontWeight = FontWeight.Bold)
                        IconButton(onClick = { EncyclopediaReaderSettings.fontSize = (EncyclopediaReaderSettings.fontSize + 1).coerceAtMost(24) }) { Icon(Icons.Default.Add, null) }
                    }
                }
            }
            Text(stringResource(R.string.encyclopedia_reader_font_family), fontWeight = FontWeight.Bold)
            Row(Modifier.fillMaxWidth().padding(vertical = 8.dp), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                listOf(
                    EncyclopediaFontChoice.DEFAULT to stringResource(R.string.encyclopedia_reader_font_default),
                    EncyclopediaFontChoice.TIMES to "Times",
                    EncyclopediaFontChoice.DTNASKH to stringResource(R.string.encyclopedia_reader_font_naskh),
                    EncyclopediaFontChoice.MANAL to stringResource(R.string.encyclopedia_reader_font_manal),
                ).forEach { (choice, label) ->
                    val selected = EncyclopediaReaderSettings.fontChoice == choice
                    Surface(
                        shape = RoundedCornerShape(10.dp),
                        color = if (selected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.surfaceVariant,
                        modifier = Modifier.weight(1f).clickable { EncyclopediaReaderSettings.fontChoice = choice },
                    ) {
                        Text(label, modifier = Modifier.padding(vertical = 10.dp), textAlign = TextAlign.Center, maxLines = 1, color = if (selected) MaterialTheme.colorScheme.onPrimary else MaterialTheme.colorScheme.onSurface)
                    }
                }
            }
            Text(stringResource(R.string.encyclopedia_reader_text_color), fontWeight = FontWeight.Bold, modifier = Modifier.padding(top = 8.dp))
            EncyclopediaColorRow(EncyclopediaReaderSettings.textColors, EncyclopediaReaderSettings.textColor) { EncyclopediaReaderSettings.textColor = it }
            Text(stringResource(R.string.encyclopedia_reader_card_background), fontWeight = FontWeight.Bold, modifier = Modifier.padding(top = 12.dp))
            EncyclopediaColorRow(EncyclopediaReaderSettings.backgrounds, EncyclopediaReaderSettings.cardBackgroundColor) { EncyclopediaReaderSettings.cardBackgroundColor = it }
            Spacer(Modifier.size(18.dp))
        }
    }
}

@Composable
private fun EncyclopediaColorRow(colors: List<Color?>, selected: Color?, onSelect: (Color?) -> Unit) {
    Row(Modifier.fillMaxWidth().padding(vertical = 8.dp), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        colors.forEach { color ->
            val display = color ?: MaterialTheme.colorScheme.surfaceVariant
            Box(
                modifier = Modifier.size(38.dp).background(display, CircleShape).clickable { onSelect(color) },
                contentAlignment = Alignment.Center,
            ) {
                if (selected == color) Icon(Icons.Default.Check, contentDescription = null, tint = if (display.luminance() < .4f) Color.White else Color.Black)
                if (color == null) Text("A", color = MaterialTheme.colorScheme.onSurface, fontWeight = FontWeight.Bold)
            }
        }
    }
}
