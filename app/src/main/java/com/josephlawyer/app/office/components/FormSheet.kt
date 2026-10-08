package com.josephlawyer.app.office.components
import androidx.activity.compose.BackHandler
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.platform.LocalContext
import android.widget.Toast
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.josephlawyer.app.R

@Composable
fun FormSheet(
    title: String,
    confirmEnabled: Boolean = true,
    confirmText: String = stringResource(R.string.common_save),
    onDismiss: () -> Unit,
    onConfirm: () -> Unit,
    titleIcon: ImageVector? = null,
    content: @Composable ColumnScope.() -> Unit,
) {
    val context = LocalContext.current
    var lastBackAt by remember { mutableLongStateOf(0L) }
    fun handleBackDismiss() {
        val now = System.currentTimeMillis()
        if (now - lastBackAt <= 2000L) {
            onDismiss()
        } else {
            lastBackAt = now
            Toast.makeText(context, "انقر مرة أخرى للخروج", Toast.LENGTH_SHORT).show()
        }
    }
    BackHandler { handleBackDismiss() }
    Dialog(
        onDismissRequest = { handleBackDismiss() },
        properties = DialogProperties(
            usePlatformDefaultWidth = false,
            decorFitsSystemWindows = false,
            // إغلاق بزر الرجوع: يتطلب نقرتين خلال ثانيتين (توست توضيحي).
            dismissOnBackPress = true,
            dismissOnClickOutside = false,
        ),
    ) {
        // صندوق يملأ الشاشة ويضبط محاذاة النافذة في المنتصف. تطبيق imePadding هنا
        // (على الحاوية الخارجية) يجعل النافذة كلها ترتفع فوق الكيبورد كوحدة واحدة
        // دون إعادة ترتيب داخلي للمحتوى، فلا يقفز التمرير إلى البداية.
        Box(
            modifier = Modifier
                .fillMaxSize()
                .imePadding(),
            contentAlignment = Alignment.Center,
        ) {
            Surface(
                shape = RoundedCornerShape(24.dp),
                color = MaterialTheme.colorScheme.surface,
                tonalElevation = 6.dp,
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp, vertical = 24.dp)
                    .heightIn(max = 640.dp)
                    .navigationBarsPadding(),
            ) {
                Column(
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    // عنوان النموذج؛ الأيقونة في جهة البداية (يمين الواجهة العربية).
                    Row(
                        modifier = Modifier.fillMaxWidth().padding(horizontal = 20.dp, vertical = 4.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        titleIcon?.let { icon ->
                            Icon(
                                imageVector = icon,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.primary,
                            )
                            Spacer(Modifier.width(10.dp))
                        }
                        Text(
                            text = title,
                            style = MaterialTheme.typography.titleLarge,
                            fontWeight = FontWeight.Bold,
                            color = MaterialTheme.colorScheme.onSurface,
                        )
                    }
                    Spacer(Modifier.height(8.dp))
                    HorizontalDivider(color = MaterialTheme.colorScheme.surfaceVariant)

                    // محتوى النموذج القابل للتمرير — يأخذ المساحة المتبقية فقط (weight)
                    // بحيث تبقى الأزرار مثبتة أسفل النافذة ولا تتحرك عند ظهور الكيبورد.
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .weight(1f, fill = false)
                            .verticalScroll(rememberScrollState())
                            .padding(horizontal = 20.dp, vertical = 12.dp),
                        content = content,
                    )

                    HorizontalDivider(color = MaterialTheme.colorScheme.surfaceVariant)

                    // أزرار الإجراءات — مثبتة دائمًا في أسفل النافذة.
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 20.dp, vertical = 12.dp),
                        horizontalArrangement = Arrangement.spacedBy(12.dp),
                    ) {
                        OutlinedButton(onClick = onDismiss, modifier = Modifier.weight(1f)) {
                            Text(stringResource(R.string.common_cancel))
                        }
                        Button(onClick = onConfirm, enabled = confirmEnabled, modifier = Modifier.weight(1f)) {
                            Text(confirmText)
                        }
                    }
                }
            }
        }
    }
}

@Composable
fun FieldLabel(text: String) {
    Box(Modifier.padding(top = 8.dp, bottom = 2.dp)) {
        Text(
            text,
            style = MaterialTheme.typography.labelLarge,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
    }
}
