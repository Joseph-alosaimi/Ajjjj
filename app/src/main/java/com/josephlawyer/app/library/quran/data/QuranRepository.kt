package com.josephlawyer.app.library.quran.data

import android.database.Cursor
import android.util.LruCache
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext

class QuranRepository(private val database: QuranDatabase) {

    private val surahCache = mutableListOf<Surah>()
    private val versesCache = LruCache<Int, List<Verse>>(6)
    private val pageCache = LruCache<Int, List<Verse>>(16)
    private val verseCache = LruCache<Long, Verse>(64)
    private val mutex = Mutex()

    private val verseColumns =
        "surah_number, number, text_ar, text_en, juz, page, sajda"

    suspend fun getSurahs(): List<Surah> = withContext(Dispatchers.IO) {
        mutex.withLock {
            if (surahCache.isNotEmpty()) return@withContext surahCache.toList()
        }
        val list = if (database.isReady()) {
            val db = database.open(readonly = true)
            db.rawQuery(
                """
            SELECT number, name_ar, name_en, name_transliteration,
                   revelation_place_ar, revelation_place_en, verses_count
            FROM surahs ORDER BY number
                """.trimIndent(),
                null,
            ).use { c ->
                buildList {
                    while (c.moveToNext()) {
                        add(c.toSurah())
                    }
                }
            }
        } else {
            // قاعدة البيانات الأصلية غير منزّلة: النسخة الإملائية المدمجة
            ImlaaSource.surahs
        }
        QuranStructure.init(list.map { it.versesCount })
        mutex.withLock {
            if (surahCache.isEmpty()) surahCache.addAll(list)
            surahCache.toList()
        }
    }

    fun cachedSurah(number: Int): Surah? =
        surahCache.firstOrNull { it.number == number }

    fun surahNameOf(number: Int): String =
        cachedSurah(number)?.nameAr ?: ImlaaSource.surahNameOf(number)

    suspend fun getSurah(number: Int): Surah? {
        cachedSurah(number)?.let { return it }
        return getSurahs().firstOrNull { it.number == number }
    }

    suspend fun getVerses(surah: Int): List<Verse> = withContext(Dispatchers.IO) {
        versesCache.get(surah)?.let { return@withContext it }
        val list = if (database.isReady()) {
            queryVerses(
                "SELECT $verseColumns FROM verses WHERE surah_number=? ORDER BY number",
                arrayOf(surah.toString()),
            )
        } else {
            ImlaaSource.versesOfSurah(surah)
        }
        versesCache.put(surah, list)
        list
    }

    suspend fun getVersesByPage(page: Int): List<Verse> = withContext(Dispatchers.IO) {
        pageCache.get(page)?.let { return@withContext it }
        val list = if (database.isReady()) {
            queryVerses(
                "SELECT $verseColumns FROM verses WHERE page=? ORDER BY surah_number, number",
                arrayOf(page.toString()),
            )
        } else {
            ImlaaSource.versesOfPage(page)
        }
        pageCache.put(page, list)
        list
    }

    suspend fun getVerse(surah: Int, ayah: Int): Verse? = withContext(Dispatchers.IO) {
        val key = surah.toLong() * 1000L + ayah
        verseCache.get(key)?.let { return@withContext it }
        val v = if (database.isReady()) {
            queryVerses(
                "SELECT $verseColumns FROM verses WHERE surah_number=? AND number=?",
                arrayOf(surah.toString(), ayah.toString()),
            ).firstOrNull()
        } else {
            ImlaaSource.verseOf(surah, ayah)
        }
        if (v != null) verseCache.put(key, v)
        v
    }

    /**
     * قائمة الأجزاء باستعلام تجميعي واحد (بدل ٣٠ استعلامًا بكلٍّ منها استعلام فرعي):
     * أول آية في الجزء = أصغر (سورة×١٠٠٠+آية)، وعدد الآيات = COUNT(*) لكل جزء.
     */
    suspend fun getJuzList(): List<JuzInfo> = withContext(Dispatchers.IO) {
        if (!database.isReady()) return@withContext ImlaaSource.juzList()
        val db = database.open(readonly = true)
        val rows = HashMap<Int, Triple<Int, Int, Int>>(32)
        db.rawQuery(
            """
            SELECT juz, MIN(surah_number * 1000 + number) AS first_pos, COUNT(*) AS cnt
            FROM verses WHERE juz BETWEEN 1 AND 30
            GROUP BY juz ORDER BY juz
            """.trimIndent(),
            null,
        ).use { c ->
            while (c.moveToNext()) {
                val juz = c.getInt(0)
                val pos = c.getInt(1)
                rows[juz] = Triple(pos / 1000, pos % 1000, c.getInt(2))
            }
        }
        (1..30).map { j ->
            val row = rows[j] ?: QuranStructure.juzStart(j).let { (s, a) -> Triple(s, a, 0) }
            JuzInfo(
                number = j,
                startSurah = row.first,
                startAyah = row.second,
                startSurahName = surahNameOf(row.first),
                verseCount = row.third,
            )
        }
    }

    /**
     * قائمة القراء — الفهرس المدمج هو المرجع الوحيد للمعرّفات حتى تبقى مجلدات
     * التلاوات والتفضيلات ثابتة تنتمي دائماً للقارئ الصحيح.
     *
     * سطور قاعدة البيانات تُدمج بأمان دون أن تغيّر هوية أي قارئ:
     *  • تُطابَق بالخادم أولاً (يُحدَّث عندها الخادم/الرواية على نفس المعرّف).
     *  • أو بالمعرّف مع تطابق الاسم تماماً (تأكيد أنه نفس القارئ).
     *  • أي سطر آخر يأخذ معرّفاً إضافياً مستقراً (يبدأ من EXTRA_ID_BASE)
     *    مُشتقاً من ترتيب خادمه الأبجدي، فلا يصطدم بمعرّفات الفهرس أبداً.
     */
    suspend fun getReciters(): List<Reciter> = withContext(Dispatchers.IO) {
        val catalog = ReciterCatalog.allReciters
        if (!database.isReady()) return@withContext catalog
        val db = runCatching { database.open(readonly = true) }.getOrNull() ?: return@withContext catalog
        val dbList = runCatching {
            db.rawQuery(
                "SELECT id, reciter_ar, reciter_en, rewaya_ar, rewaya_en, server FROM audio ORDER BY reciter_ar",
                null,
            ).use { c ->
                buildList {
                    while (c.moveToNext()) {
                        add(
                            Reciter(
                                id = c.getInt(0),
                                nameAr = c.str(1),
                                nameEn = c.str(2),
                                rewayaAr = c.str(3),
                                rewayaEn = c.str(4),
                                server = normalizeServerUrl(c.str(5)),
                            ),
                        )
                    }
                }
            }
        }.getOrDefault(emptyList())

        if (dbList.isEmpty()) return@withContext catalog

        fun normServer(s: String) = normalizeServerUrl(s).lowercase()
        fun normName(s: String) = s.trim().replace(Regex("\\s+"), " ")

        val merged = LinkedHashMap<Int, Reciter>()
        catalog.forEach { merged[it.id] = it }
        val byServer = catalog.associateBy { normServer(it.server) }

        // السطور غير المطابقة تحصل على معرّفات إضافية مستقرة (لا تصطدم بالفهرس)
        val extrasRaw = ArrayList<Reciter>()
        for (row in dbList) {
            val bySrv = byServer[normServer(row.server)]
            if (bySrv != null) {
                // نفس القارئ (تأكّد بالخادم): يبقى معرّف الفهرس واسماه، ويُحدَّث الخادم فقط
                merged[bySrv.id] = bySrv.copy(
                    server = row.server,
                    rewayaAr = row.rewayaAr.ifBlank { bySrv.rewayaAr },
                    rewayaEn = row.rewayaEn.ifBlank { bySrv.rewayaEn },
                )
                continue
            }
            val sameId = merged[row.id]
            if (sameId != null && normName(sameId.nameAr) == normName(row.nameAr)) {
                // نفس القارئ (تأكّد بالمعرّف مع تطابق الاسم): يُحدَّث الخادم فقط
                merged[row.id] = sameId.copy(
                    server = row.server,
                    rewayaAr = row.rewayaAr.ifBlank { sameId.rewayaAr },
                    rewayaEn = row.rewayaEn.ifBlank { sameId.rewayaEn },
                )
                continue
            }
            if (row.server.isNotBlank()) extrasRaw += row
        }
        extrasRaw
            .distinctBy { normServer(it.server) }
            .sortedBy { normServer(it.server) }
            .forEachIndexed { i, row -> merged[EXTRA_ID_BASE + i] = row.copy(id = EXTRA_ID_BASE + i) }

        merged.values.toList()
    }

    companion object {
        /** أول معرّف للقراء الإضافيين من قاعدة البيانات (فوق نطاق الفهرس المدمج دائماً). */
        const val EXTRA_ID_BASE = 1000

        private val multiSlash = Regex("(?<!:)/{2,}")

        /**
         * توحيد رابط الخادم للمطابقة: إزالة الفراغات، طيّ الشرطات المائلة المتكررة
         * (`net//nathier` ← `net/nathier`) دون المسّ بـ `https://`، وحذف الشرطة الختامية.
         */
        fun normalizeServerUrl(s: String): String = s.trim().replace(multiSlash, "/").trimEnd('/')
    }

    /**
     * البحث في المصحف.
     *
     * عند جاهزية القاعدة يُستخدم جدول `search_index` (المبني من النص الإملائي أثناء التجهيز):
     * المطابقة على `text_norm`، والنص المعروض بحسب الرسم المطلوب — إملائي من `text_imlaa`
     * أو رسم المصحف من `verses.text_ar`. وإلا (وضع الإملائي دون قاعدة) يُبحث في الذاكرة.
     */
    suspend fun search(query: String, limit: Int = 120, script: String = "imlaa"): List<SearchHit> =
        withContext(Dispatchers.IO) {
            val q = ArabicText.normalize(query)
            if (q.length < 2) return@withContext emptyList()
            if (!database.isReady()) return@withContext ImlaaSource.search(query, limit)
            val fromIndex = runCatching { searchIndex(q, limit, script) }.getOrNull()
            if (fromIndex != null) return@withContext fromIndex
            // الفهرس غير موجود بعد (تجهيز قديم) — سقوط آمن للبحث في الذاكرة إن كان الإملاء محمّلًا
            ImlaaSource.search(query, limit)
        }

    private fun searchIndex(qNorm: String, limit: Int, script: String): List<SearchHit> {
        val db = database.open(readonly = true)
        val displayColumn = if (script == "imlaa") "si.text_imlaa" else "v.text_ar"
        return db.rawQuery(
            """
            SELECT si.surah, si.ayah, $displayColumn, v.text_en, s.name_ar, v.juz
            FROM search_index si
            JOIN verses v ON v.surah_number = si.surah AND v.number = si.ayah
            JOIN surahs s ON s.number = si.surah
            WHERE instr(si.text_norm, ?) > 0
            ORDER BY si.surah, si.ayah
            LIMIT ?
            """.trimIndent(),
            arrayOf(qNorm, limit.toString()),
        ).use { c ->
            buildList {
                while (c.moveToNext()) {
                    add(
                        SearchHit(
                            surahNumber = c.getInt(0),
                            ayah = c.getInt(1),
                            textAr = c.str(2),
                            textEn = c.str(3),
                            surahNameAr = c.str(4),
                            juz = c.getInt(5),
                        ),
                    )
                }
            }
        }
    }

    suspend fun randomVerse(): Verse? = withContext(Dispatchers.IO) {
        if (!database.isReady()) return@withContext ImlaaSource.randomVerse()
        queryVerses(
            "SELECT $verseColumns FROM verses ORDER BY RANDOM() LIMIT 1",
            emptyArray(),
        ).firstOrNull()
    }

    private fun queryVerses(sql: String, args: Array<String>): List<Verse> {
        val db = database.open(readonly = true)
        return db.rawQuery(sql, args).use { c ->
            buildList {
                while (c.moveToNext()) {
                    add(
                        Verse(
                            surahNumber = c.getInt(0),
                            number = c.getInt(1),
                            textAr = c.str(2),
                            textEn = c.str(3),
                            juz = c.getInt(4),
                            page = c.getInt(5),
                            sajda = c.getInt(6) != 0,
                        ),
                    )
                }
            }
        }
    }

    private fun Cursor.toSurah() = Surah(
        number = getInt(0),
        nameAr = str(1),
        nameEn = str(2),
        transliteration = str(3),
        revelationAr = str(4),
        revelationEn = str(5),
        versesCount = getInt(6),
    )

    private fun Cursor.str(i: Int): String = getString(i) ?: ""
}
