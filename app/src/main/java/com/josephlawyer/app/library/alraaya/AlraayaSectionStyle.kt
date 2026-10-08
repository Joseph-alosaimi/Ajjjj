package com.josephlawyer.app.library.alraaya

import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Article
import androidx.compose.material.icons.filled.Gavel
import androidx.compose.material.icons.filled.Info
import androidx.compose.material.icons.filled.LibraryBooks
import androidx.compose.material.icons.filled.MenuBook
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector

// ═══════════════════════════════════════════════════════════════
// أيقونة ولون كل قسم من أقسام المادة (المذكرة/الأحكام/الشرح/الفقه)
// ═══════════════════════════════════════════════════════════════

internal fun sectionIcon(name: String): ImageVector = when { "المذكرة" in name -> Icons.Default.Article; "الأحكام" in name -> Icons.Default.Gavel; "شرح" in name -> Icons.Default.MenuBook; "الفقه" in name -> Icons.Default.LibraryBooks; else -> Icons.Default.Info }
internal fun sectionColor(name: String): Color = when { "المذكرة" in name -> Color(0xFF1565C0); "الأحكام" in name -> Color(0xFFC62828); "شرح" in name -> Color(0xFF2E7D32); "الفقه" in name -> Color(0xFF6A1B9A); else -> Color(0xFF455A64) }
