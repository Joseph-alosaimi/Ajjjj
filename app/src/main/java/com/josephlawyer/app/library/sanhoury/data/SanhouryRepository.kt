package com.josephlawyer.app.library.sanhoury.data

import android.content.Context
import com.josephlawyer.app.core.data.local.EmbeddedJsonAssets
import com.josephlawyer.app.core.data.local.RemoteAssetException
import com.josephlawyer.app.core.data.local.RemoteAssets
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.decodeFromStream

/**
 * مستودع قراءة مجلدات موسوعة السنهوري/التعاليق من assets.
 * كل مجلد ملف JSON مستقل ومضغوط، يُقرأ ويُحلَّل عند الطلب، ثم يُخزَّن في ذاكرة
 * مؤقتة **مشتركة ومحدودة الحجم** طوال حياة العملية (لا حاجة لقاعدة بيانات — المحتوى
 * للقراءة فقط).
 *
 * === إصلاح: تراكم مستندات كبيرة في الذاكرة دون حد أقصى ===
 * كانت الذاكرة المؤقتة (`HashMap`) عضوًا في كل نسخة [SanhouryRepository] على حدة
 * (`private val cache = HashMap...`)، ولأن كل [com.josephlawyer.app.library.sanhoury.SanhouryViewModel]
 * يُنشئ نسخة [SanhouryRepository] خاصة به ويرتبط بمفتاح مستقل لكل مجلد
 * (`viewModel(key = "$sourceKey-$volume")` في SanhouryReaderScreen.kt)، فإن فتح
 * عدة مجلدات متتالية دون الرجوع للخلف كان يُبقي كل نموذج عرض (ومعه مستنده الكامل
 * المُحلَّل من JSON) حيًا في الذاكرة في آنٍ واحد بلا أي سقف.
 *
 * الحل: نقل الذاكرة المؤقتة إلى [companion object] (نطاق تطبيق واحد مشترك بين كل
 * نسخ المستودع) وتحويلها إلى ذاكرة LRU محدودة بحد أقصى ثابت [MAX_CACHED_DOCUMENTS]
 * (3 مستندات). الآن بصرف النظر عن عدد نسخ [SanhouryViewModel]/[SanhouryRepository]
 * الحيّة في آنٍ واحد، لا يمكن لأكثر من 3 مستندات ثقيلة أن تبقى محمَّلة بالكامل في
 * الذاكرة معًا — فتح مجلد رابع يُخلي أقدم مجلد استُخدم (Least Recently Used) تلقائيًا.
 */
class SanhouryRepository(private val context: Context) {
    private val json = Json { ignoreUnknownKeys = true; isLenient = true; coerceInputValues = true }
    private var taaliqEpochSeen = 0

    fun clearLoadedDocuments() {
        synchronized(cacheLock) { sharedCache.clear() }
    }

    private companion object {
        /** الحد الأقصى لعدد المستندات الكاملة المحمَّلة في الذاكرة معًا في أي لحظة. */
        const val MAX_CACHED_DOCUMENTS = 3

        /**
         * ذاكرة مؤقتة مشتركة بين كل نسخ [SanhouryRepository] في التطبيق (نطاق العملية
         * الواحدة)، لا نطاق نسخة واحدة من المستودع. `accessOrder = true` تجعل
         * [LinkedHashMap] يعيد ترتيب مفاتيحه حسب آخر استخدام (قراءة أو كتابة)، فيصبح
         * أول عنصر في الترتيب هو الأقدم استخدامًا دائمًا — وهو ما تحذفه [removeEldestEntry]
         * تلقائيًا فور تجاوز الحد الأقصى، محققةً سياسة LRU حقيقية بأقل تعقيد ممكن.
         */
        val sharedCache: LinkedHashMap<String, SanhouryDocument> = object : LinkedHashMap<String, SanhouryDocument>(
            MAX_CACHED_DOCUMENTS,
            0.75f,
            true,
        ) {
            override fun removeEldestEntry(eldest: MutableMap.MutableEntry<String, SanhouryDocument>?): Boolean =
                size > MAX_CACHED_DOCUMENTS
        }

        /** كل الوصول للذاكرة المؤقتة المشتركة يمر عبر هذا القفل لتفادي تعارض قراءة/كتابة متزامنة من ViewModels مختلفة. */
        val cacheLock = Any()
    }

    /**
     * يحمّل مجلدًا (volume) من مصدر مُحدَّد. يُبنى مسار الأصل من [assetDir] و
     * [filePrefix]؛ الافتراضي مجلد السنهوري، ويُعاد استخدامه لتبويب «التعاليق»
     * بتمرير مجلده واسم ملفاته. يُخزَّن في الذاكرة المؤقتة المشتركة المحدودة الحجم
     * بمفتاح المسار الكامل.
     */
    suspend fun loadVolume(
        volume: Int,
        assetDir: String = "sanhoury",
        filePrefix: String = "sanhoury_vol",
    ): Result<SanhouryDocument> = withContext(Dispatchers.IO) {
        val fileName = "$assetDir/$filePrefix$volume.json"
        if (assetDir == "taaliq") {
            if (RemoteAssets.taaliqCacheEpoch != taaliqEpochSeen) {
                synchronized(cacheLock) {
                    sharedCache.keys.filter { it.startsWith("taaliq/") }.forEach { sharedCache.remove(it) }
                }
                taaliqEpochSeen = RemoteAssets.taaliqCacheEpoch
            }
            if (RemoteAssets.taaliqRevoked) {
                return@withContext Result.failure(RemoteAssetException.NotAvailable())
            }
        }
        synchronized(cacheLock) { sharedCache[fileName] }?.let { return@withContext Result.success(it) }
        val result = runCatching {
            EmbeddedJsonAssets.openDecoded(context.applicationContext, fileName).use { stream ->
                json.decodeFromStream<SanhouryDocument>(stream)
            }
        }
        result.onSuccess { doc ->
            // نتحقق أن الوثيقة المُفكّكة سليمة الحد الأدنى قبل تخزينها في الذاكرة المؤقتة.
            if (doc.blocks.isNotEmpty()) {
                synchronized(cacheLock) { sharedCache[fileName] = doc }
            }
        }
        result
    }
}
