package com.josephlawyer.app.library.encyclopedia

import androidx.compose.ui.res.stringResource
import com.josephlawyer.app.online.data.SavedJudicialRule
import kotlinx.coroutines.flow.filter
import kotlinx.serialization.Serializable

@Serializable
internal data class JudicialRule(
    val serial: String = "",
    val typeNumber: String = "",
    val issue: String = "",
    val page: String = "",
    val appeal: String = "",
    val summary: String = "",
    val subject: String = "",
) {
    val serialNumber: Int get() = serial.extractFirstNumber()
    val category: String get() = ruleCategory(typeNumber)

    /**
     * نص النسخ الكامل للقاعدة. يستقبل النصوص الجاهزة (المُقرأة مسبقًا عبر
     * stringResource() في سياق composable) بدل قراءتها هنا مباشرة، لأن هذه
     * الدالة تُستدعى من دالة عادية غير composable (copyRule).
     */
    fun buildCopyText(defaultTitle: String, summaryLabel: String, subjectLabel: String, dash: String): String =
        buildString {
            appendLine(typeNumber.ifBlank { defaultTitle })
            listOf(issue, page, appeal).filter { it.isNotBlank() }.forEach { appendLine(it) }
            appendLine()
            appendLine(summaryLabel)
            appendLine(summary.ifBlank { dash })
            appendLine()
            appendLine(subjectLabel)
            appendLine(subject.ifBlank { dash })
        }
}

internal fun JudicialRule.toSavedJudicialRule(): SavedJudicialRule = SavedJudicialRule(
    serial = serial,
    typeNumber = typeNumber,
    issue = issue,
    page = page,
    appeal = appeal,
    summary = summary,
    subject = subject,
)

internal fun SavedJudicialRule.toJudicialRule(): JudicialRule = JudicialRule(
    serial = serial,
    typeNumber = typeNumber,
    issue = issue,
    page = page,
    appeal = appeal,
    summary = summary,
    subject = subject,
)
