package com.josephlawyer.app.tools.zakat.data

import kotlinx.serialization.Serializable
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import java.util.UUID

/** القيم الافتراضية لأسعار السوق بالريال اليمني */
object ZakatDefaults {
    const val GOLD_24 = 74_000.0
    const val SILVER = 525.0
    const val FITR = 500.0
}

@Serializable
data class ZakatPrices(
    val gold24PerGram: Double = ZakatDefaults.GOLD_24,
    val silverPerGram: Double = ZakatDefaults.SILVER,
    val fitrAmount: Double = ZakatDefaults.FITR,
)

enum class ZakatKind(val title: String) {
    GOLD("الذهب"),
    SILVER("الفضة"),
    CASH("المال"),
    TRADE("التجارة"),
    CROPS("الزروع والمحاصيل"),
    LIVESTOCK("الأنعام"),
    RIKAZ("الركاز وباطن الأرض"),
    FITR("زكاة الفطر"),
}

enum class LivestockKind(val title: String) {
    CAMELS("إبل"),
    CATTLE("بقر"),
    SHEEP("غنم"),
}

data class ZakatResult(
    val kind: ZakatKind,
    val title: String,
    val details: String,
    val zakatAmount: Double,
    val zakatText: String,
    val reachedNisab: Boolean,
    val nisabNote: String,
)

@Serializable
data class ZakatHistoryEntry(
    val id: String = UUID.randomUUID().toString(),
    val title: String,
    val details: String,
    val zakatText: String,
    val timestamp: Long = System.currentTimeMillis(),
)

object ZakatFormatters {
    fun money(value: Double): String {
        if (value == 0.0) return "0"
        val isWhole = value == value.toLong().toDouble() && value < Long.MAX_VALUE.toDouble()
        return if (isWhole) {
            formatIntPart(value.toLong().toString())
        } else {
            val parts = String.format(Locale.US, "%.2f", value).split('.')
            val intPart = formatIntPart(parts[0])
            val decPart = parts[1].trimEnd('0')
            if (decPart.isNotEmpty()) "$intPart.$decPart" else intPart
        }
    }

    fun amount(value: Double): String {
        return if (value == value.toLong().toDouble() && value < Long.MAX_VALUE.toDouble()) {
            value.toLong().toString()
        } else {
            String.format(Locale.US, "%.2f", value).trimEnd('0').trimEnd('.')
        }
    }

    fun parseNumber(text: String): Double? {
        val cleaned = text.replace(",", "").trim()
        return cleaned.toDoubleOrNull()
    }

    fun date(timestamp: Long): String {
        val sdf = SimpleDateFormat("yyyy/MM/dd - HH:mm", Locale.getDefault())
        return sdf.format(Date(timestamp))
    }

    private fun formatIntPart(s: String): String {
        val negative = s.startsWith("-")
        val digits = if (negative) s.substring(1) else s
        val sb = StringBuilder()
        var count = 0
        for (i in digits.length - 1 downTo 0) {
            if (count > 0 && count % 3 == 0) sb.insert(0, ',')
            sb.insert(0, digits[i])
            count++
        }
        if (negative) sb.insert(0, '-')
        return sb.toString()
    }
}

object ZakatCalculator {
    fun gold(weightGrams: Double, karat: Int, prices: ZakatPrices): ZakatResult {
        val pureWeight = weightGrams * karat / 24.0
        val nisabGrams = 85.0
        val reached = pureWeight >= nisabGrams
        val totalValue = pureWeight * prices.gold24PerGram
        val zakat = if (reached) totalValue * 0.025 else 0.0
        return ZakatResult(
            kind = ZakatKind.GOLD,
            title = "زكاة الذهب (عيار $karat)",
            details = "${ZakatFormatters.money(weightGrams)} جرام عيار $karat = ${ZakatFormatters.money(pureWeight)} جرام خالص\n" +
                "القيمة: ${ZakatFormatters.money(totalValue)} ر.ي",
            zakatAmount = zakat,
            zakatText = if (reached) "${ZakatFormatters.money(zakat)} ر.ي" else "لم يبلغ النصاب",
            reachedNisab = reached,
            nisabNote = "النصاب: $nisabGrams جرام عيار 24 = ${ZakatFormatters.money(nisabGrams * prices.gold24PerGram)} ر.ي",
        )
    }

    fun silver(weightGrams: Double, prices: ZakatPrices): ZakatResult {
        val nisabGrams = 595.0
        val reached = weightGrams >= nisabGrams
        val totalValue = weightGrams * prices.silverPerGram
        val zakat = if (reached) totalValue * 0.025 else 0.0
        return ZakatResult(
            kind = ZakatKind.SILVER,
            title = "زكاة الفضة",
            details = "${ZakatFormatters.money(weightGrams)} جرام × ${ZakatFormatters.money(prices.silverPerGram)} = ${ZakatFormatters.money(totalValue)} ر.ي",
            zakatAmount = zakat,
            zakatText = if (reached) "${ZakatFormatters.money(zakat)} ر.ي" else "لم يبلغ النصاب",
            reachedNisab = reached,
            nisabNote = "النصاب: $nisabGrams جرام = ${ZakatFormatters.money(nisabGrams * prices.silverPerGram)} ر.ي",
        )
    }

    fun cash(amount: Double, prices: ZakatPrices): ZakatResult {
        val nisab = 85.0 * prices.gold24PerGram
        val reached = amount >= nisab
        val zakat = if (reached) amount * 0.025 else 0.0
        return ZakatResult(
            kind = ZakatKind.CASH,
            title = "زكاة المال",
            details = "المبلغ: ${ZakatFormatters.money(amount)} ر.ي",
            zakatAmount = zakat,
            zakatText = if (reached) "${ZakatFormatters.money(zakat)} ر.ي" else "لم يبلغ النصاب",
            reachedNisab = reached,
            nisabNote = "النصاب: ${ZakatFormatters.money(nisab)} ر.ي (ما يعادل 85 جرام ذهب)",
        )
    }

    fun trade(amount: Double, prices: ZakatPrices): ZakatResult {
        val nisab = 85.0 * prices.gold24PerGram
        val reached = amount >= nisab
        val zakat = if (reached) amount * 0.025 else 0.0
        return ZakatResult(
            kind = ZakatKind.TRADE,
            title = "زكاة عروض التجارة",
            details = "قيمة البضاعة: ${ZakatFormatters.money(amount)} ر.ي",
            zakatAmount = zakat,
            zakatText = if (reached) "${ZakatFormatters.money(zakat)} ر.ي" else "لم يبلغ النصاب",
            reachedNisab = reached,
            nisabNote = "النصاب: ${ZakatFormatters.money(nisab)} ر.ي (ما يعادل 85 جرام ذهب)",
        )
    }

    fun crops(weightKg: Double, irrigated: Boolean, pricePerKg: Double?): ZakatResult {
        val nisabKg = 653.0
        val reached = weightKg >= nisabKg
        val rate = if (irrigated) 0.05 else 0.10
        val zakatWeight = if (reached) weightKg * rate else 0.0
        val rateLabel = if (irrigated) "5% (مسقي)" else "10% (سقي المطر)"
        val zakatText = if (!reached) {
            "لم يبلغ النصاب"
        } else if (pricePerKg != null && pricePerKg > 0) {
            "${ZakatFormatters.money(zakatWeight)} كجم ≈ ${ZakatFormatters.money(zakatWeight * pricePerKg)} ر.ي"
        } else {
            "${ZakatFormatters.money(zakatWeight)} كجم"
        }
        return ZakatResult(
            kind = ZakatKind.CROPS,
            title = "زكاة الزروع والمحاصيل",
            details = "الوزن: ${ZakatFormatters.money(weightKg)} كجم · النسبة: $rateLabel",
            zakatAmount = if (pricePerKg != null && pricePerKg > 0) zakatWeight * pricePerKg else zakatWeight,
            zakatText = zakatText,
            reachedNisab = reached,
            nisabNote = "النصاب: $nisabKg كجم",
        )
    }

    /** زكاة الركاز وما يخرج من باطن الأرض: الخمس (20%) بلا نصاب على القول المعتمد. */
    fun rikaz(amount: Double): ZakatResult {
        val zakat = if (amount > 0) amount * 0.20 else 0.0
        val reached = amount > 0
        return ZakatResult(
            kind = ZakatKind.RIKAZ,
            title = "زكاة الركاز وباطن الأرض",
            details = "القيمة: ${ZakatFormatters.money(amount)} ر.ي · النسبة: 20% (الخُمس)",
            zakatAmount = zakat,
            zakatText = if (reached) "${ZakatFormatters.money(zakat)} ر.ي" else "أدخل قيمة صحيحة",
            reachedNisab = reached,
            nisabNote = "الركاز وما في حكمه من باطن الأرض: فيه الخمس دون اشتراط نصاب",
        )
    }

    fun livestock(kind: LivestockKind, count: Int): ZakatResult {
        val (reached, zakatDesc, nisabNote) = when (kind) {
            LivestockKind.CAMELS -> {
                val desc = when {
                    count < 5 -> null
                    count <= 9 -> "شاة واحدة"
                    count <= 14 -> "شاتان"
                    count <= 19 -> "3 شياه"
                    count <= 24 -> "4 شياه"
                    count <= 35 -> "بنت مخاض (ناقة عمرها سنة)"
                    count <= 45 -> "بنت لبون (ناقة عمرها سنتان)"
                    count <= 60 -> "حقة (ناقة عمرها 3 سنوات)"
                    count <= 75 -> "جذعة (ناقة عمرها 4 سنوات)"
                    count <= 90 -> "بنتا لبون"
                    count <= 120 -> "حقتان"
                    else -> "في كل 40 بنت لبون وفي كل 50 حقة"
                }
                Triple(desc != null, desc ?: "لم يبلغ النصاب", "النصاب: 5 رؤوس")
            }
            LivestockKind.CATTLE -> {
                val desc = when {
                    count < 30 -> null
                    count <= 39 -> "تبيع أو تبيعة (عمرها سنة)"
                    count <= 59 -> "مسنة (عمرها سنتان)"
                    else -> "في كل 30 تبيع وفي كل 40 مسنة"
                }
                Triple(desc != null, desc ?: "لم يبلغ النصاب", "النصاب: 30 رأساً")
            }
            LivestockKind.SHEEP -> {
                val desc = when {
                    count < 40 -> null
                    count <= 120 -> "شاة واحدة"
                    count <= 200 -> "شاتان"
                    count <= 399 -> "3 شياه"
                    else -> "${count / 100} شياه (في كل 100 شاة)"
                }
                Triple(desc != null, desc ?: "لم يبلغ النصاب", "النصاب: 40 رأساً")
            }
        }
        return ZakatResult(
            kind = ZakatKind.LIVESTOCK,
            title = "زكاة ${kind.title}",
            details = "العدد: $count رأس",
            zakatAmount = 0.0,
            zakatText = zakatDesc,
            reachedNisab = reached,
            nisabNote = nisabNote,
        )
    }

    fun fitr(people: Int, prices: ZakatPrices): ZakatResult {
        val total = people * prices.fitrAmount
        return ZakatResult(
            kind = ZakatKind.FITR,
            title = "زكاة الفطر",
            details = "$people فرد × ${ZakatFormatters.money(prices.fitrAmount)} ر.ي",
            zakatAmount = total,
            zakatText = "${ZakatFormatters.money(total)} ر.ي",
            reachedNisab = true,
            nisabNote = "واجبة على كل مسلم",
        )
    }
}
