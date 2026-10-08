package com.josephlawyer.app.library.quran.viewmodel

import android.app.Application
import android.content.ComponentName
import android.net.Uri
import androidx.annotation.OptIn
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import androidx.media3.common.MediaItem
import androidx.media3.common.MediaMetadata
import androidx.media3.common.PlaybackException
import androidx.media3.common.PlaybackParameters
import androidx.media3.common.Player
import androidx.media3.common.util.UnstableApi
import androidx.media3.session.MediaController
import androidx.media3.session.SessionToken
import com.josephlawyer.app.library.data.NetworkMonitor
import com.josephlawyer.app.library.quran.QuranServices
import com.josephlawyer.app.library.quran.data.DownloadState
import com.josephlawyer.app.library.quran.data.DownloadStats
import com.josephlawyer.app.library.quran.data.MigrationResult
import com.josephlawyer.app.library.quran.data.Reciter
import com.josephlawyer.app.library.quran.data.StorageInfo
import com.josephlawyer.app.library.quran.data.StorageOption
import com.josephlawyer.app.library.quran.data.SurahDownloadItem
import com.josephlawyer.app.library.quran.playback.QuranPlaybackService
import com.google.common.util.concurrent.ListenableFuture
import com.josephlawyer.app.library.quran.util.ListenableFutures
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asSharedFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import kotlinx.coroutines.suspendCancellableCoroutine
import kotlinx.coroutines.withContext
import java.net.HttpURLConnection
import java.net.URL
import java.util.concurrent.CancellationException
import kotlin.coroutines.resume
import kotlin.coroutines.resumeWithException

/**
 * ViewModel لتشغيل التلاوة عبر Media3 MediaController + MediaSessionService
 * بحيث تستمر التلاوة في الخلفية مع إشعار الوسائط.
 *
 * تحسينات الأداء:
 *  • قائمة تشغيل الـ 114 سورة تُبنى مرة واحدة لكل قارئ وتُخزّن مؤقتاً.
 *  • تبديل السورة داخل نفس القارئ يتم بـ seek فوري بدل إعادة تحميل القائمة.
 *  • حلقة تحديث الموضع تعمل فقط أثناء التشغيل الفعلي.
 */
@OptIn(UnstableApi::class)
class PlayerViewModel(application: Application) : AndroidViewModel(application) {

    private val app = QuranServices.get(application)
    private val settings = app.settingsRepository
    private val downloader = app.audioDownloader
    private val network = NetworkMonitor.get(application)

    private var controllerFuture: ListenableFuture<MediaController>? = null
    private var controller: MediaController? = null
    private var progressJob: Job? = null
    private var playerListener: Player.Listener? = null

    // ذاكرة مؤقتة لقائمة التشغيل
    private var cachedPlaylistReciterId: Int = -1
    private var cachedPlaylistVersion: Long = -1L
    private var cachedPlaylist: List<MediaItem> = emptyList()

    // القارئ المُحمّل فعلياً داخل المشغّل
    private var loadedReciterId: Int = -1
    private var loadedVersion: Long = -1L

    private val _reciters = MutableStateFlow<List<Reciter>>(emptyList())
    val reciters: StateFlow<List<Reciter>> = _reciters.asStateFlow()

    private val _currentReciter = MutableStateFlow<Reciter?>(null)
    val currentReciter: StateFlow<Reciter?> = _currentReciter.asStateFlow()

    private val _surahNumber = MutableStateFlow(1)
    val surahNumber: StateFlow<Int> = _surahNumber.asStateFlow()

    private val _isPlaying = MutableStateFlow(false)
    val isPlaying: StateFlow<Boolean> = _isPlaying.asStateFlow()

    private val _isPreparing = MutableStateFlow(false)
    val isPreparing: StateFlow<Boolean> = _isPreparing.asStateFlow()

    private val _position = MutableStateFlow(0)
    val position: StateFlow<Int> = _position.asStateFlow()

    private val _duration = MutableStateFlow(0)
    val duration: StateFlow<Int> = _duration.asStateFlow()

    private val _miniVisible = MutableStateFlow(false)
    val miniVisible: StateFlow<Boolean> = _miniVisible.asStateFlow()

    private val _speed = MutableStateFlow(1.0f)
    val speed: StateFlow<Float> = _speed.asStateFlow()

    private val _isRepeatSurah = MutableStateFlow(false)
    val isRepeatSurah: StateFlow<Boolean> = _isRepeatSurah.asStateFlow()

    private val _isShuffle = MutableStateFlow(false)
    val isShuffle: StateFlow<Boolean> = _isShuffle.asStateFlow()

    private val _isOnline = MutableStateFlow(true)
    val isOnline: StateFlow<Boolean> = _isOnline.asStateFlow()

    private val _error = MutableSharedFlow<String>(extraBufferCapacity = 4)
    val error: SharedFlow<String> = _error.asSharedFlow()

    private val _message = MutableSharedFlow<String>(extraBufferCapacity = 4)
    val message: SharedFlow<String> = _message.asSharedFlow()

    val defaultReciterId = settings.defaultReciter
    val favReciters = settings.favReciters
    /** التلاوات المفضّلة (سورة بصوت قارئ محدّد) */
    val favRecitations = settings.favRecitations
    val lastPlayedSurah = settings.lastPlayedSurah
    val playbackSpeed = settings.playbackSpeed

    // ── حالة التنزيلات ───────────────────────────────────────────────────────
    val activeDownloadsMap: StateFlow<Map<String, SurahDownloadItem>> = downloader.activeDownloadsMap
    val catalogVersion: StateFlow<Long> = downloader.catalogVersion
    val dualVerificationState = downloader.dualVerificationState
    val incompleteDownloadsCount = downloader.incompleteDownloadsCount
    val pausedDownloadsCount = downloader.pausedCount
    val isVerifying = downloader.isVerifying
    val indexReady: StateFlow<Boolean> = downloader.indexReady
    val downloadStats: StateFlow<DownloadStats> = downloader.stats
    val storageInfo: StateFlow<StorageInfo> = downloader.storageInfo
    val isMigrating = downloader.isMigrating
    val migrationProgress = downloader.migrationProgress

    fun runDualVerification() = viewModelScope.launch {
        val list = _reciters.value
        val result = if (list.isEmpty()) downloader.runDualVerification()
        else downloader.runDualVerification(list)
        if (result.message.isNotBlank()) _message.emit(result.message)
    }

    fun resumeIncompleteDownloads() = downloader.resumeAllIncomplete()

    // ── استعلامات فورية (O(1) من الفهرس، بدون قراءة قرص) ─────────────────────
    fun downloadedSurahs(reciter: Reciter): List<Int> = downloader.downloadedSurahs(reciter)
    fun downloadedSurahSet(reciterId: Int): Set<Int> = downloader.downloadedSurahSet(reciterId)
    fun downloadedCount(reciterId: Int): Int = downloader.downloadedCount(reciterId)
    fun sizeOf(reciter: Reciter): Long = downloader.sizeOf(reciter)
    fun totalDownloadSize(): Long = downloader.totalSize()
    fun hasLocal(reciter: Reciter, surah: Int): Boolean = downloader.hasLocal(reciter, surah)
    fun localUri(reciter: Reciter, surah: Int): Uri? = downloader.localUri(reciter, surah)
    fun getSurahFileSize(reciter: Reciter, surah: Int): Long = downloader.surahFileSize(reciter, surah)
    fun getSurahDownloadState(reciterId: Int, surahNumber: Int): StateFlow<SurahDownloadItem> =
        downloader.getItemState(reciterId, surahNumber)

    /** تحرير حالات الصفوف غير النشطة من الذاكرة عند مغادرة شاشة التنزيلات. */
    fun trimIdleDownloadStates() = downloader.trimIdleItemStates()

    // ── إدارة مكان حفظ التلاوات ──────────────────────────────────────────────
    suspend fun storageOptions(): List<StorageOption> = withContext(Dispatchers.IO) { downloader.storageOptions() }
    fun currentStorageId(): String = downloader.currentStorageId()
    fun hasAudioStorageFolder(): Boolean = downloader.hasStorageFolder()
    fun currentStorageTreeUri(): Uri? = downloader.getStorageTreeUri()
    fun audioStoragePath(): String = downloader.storageDisplayPath()

    fun selectStorage(id: String) {
        viewModelScope.launch {
            val ok = downloader.selectStorage(id)
            if (ok) _message.emit("تم تغيير مكان حفظ التلاوات")
            else _error.emit("تعذّر استخدام هذا المكان للحفظ")
        }
    }

    fun setAudioStorageFolder(uri: Uri, moveExisting: Boolean = false) {
        viewModelScope.launch {
            val ok = downloader.setCustomStorageFolder(uri, moveExisting)
            if (ok) _message.emit(
                if (moveExisting) "تم اعتماد المجلد ونقل التلاوات إليه"
                else "تم اعتماد المجلد المخصّص لحفظ التلاوات",
            )
            else _error.emit("تعذّر الكتابة في المجلد المختار — اختر مجلداً آخر")
        }
    }

    fun clearCustomStorageFolder() {
        downloader.clearStorageTreeUri()
        viewModelScope.launch { _message.emit("تمت العودة لذاكرة الجهاز") }
    }

    fun migrateStorage(targetId: String) {
        viewModelScope.launch {
            val result: MigrationResult = downloader.migrateStorage(targetId)
            if (result.isSuccess) _message.emit(result.message) else _error.emit(result.message)
        }
    }

    // ── أوامر التنزيل ────────────────────────────────────────────────────────
    fun startDownload(reciter: Reciter, surah: Int, scope: CoroutineScope = viewModelScope) =
        downloader.downloadSurah(reciter, surah)

    fun pauseDownload(reciter: Reciter, surah: Int) = downloader.pauseSurah(reciter, surah)

    fun resumeDownload(reciter: Reciter, surah: Int, scope: CoroutineScope = viewModelScope) =
        downloader.resumeSurah(reciter, surah)

    fun retryDownload(reciter: Reciter, surah: Int, scope: CoroutineScope = viewModelScope) =
        downloader.retrySurah(reciter, surah)

    fun cancelDownload(reciter: Reciter, surah: Int) = downloader.cancelSurah(reciter, surah)

    fun startDownloadMany(
        reciter: Reciter,
        surahs: List<Int>,
        scope: CoroutineScope = viewModelScope,
        onItemComplete: ((Int, Boolean) -> Unit)? = null,
    ) = downloader.downloadMany(reciter, surahs, onItemComplete = onItemComplete)

    fun startDownloadAll(
        reciter: Reciter,
        scope: CoroutineScope = viewModelScope,
        onItemComplete: ((Int, Boolean) -> Unit)? = null,
    ) = downloader.downloadAll(reciter, onItemComplete = onItemComplete)

    fun pauseAllDownloads(reciter: Reciter) = downloader.pauseAll(reciter)
    fun resumeAllDownloads(reciter: Reciter, scope: CoroutineScope = viewModelScope) = downloader.resumeAll(reciter)
    fun cancelDownloads(reciter: Reciter) = downloader.cancelAll(reciter)

    fun deleteDownload(reciter: Reciter, surah: Int, scope: CoroutineScope = viewModelScope) =
        viewModelScope.launch(Dispatchers.IO) { downloader.deleteLocal(reciter, surah) }

    fun deleteAllDownloads(reciter: Reciter, scope: CoroutineScope = viewModelScope) =
        viewModelScope.launch(Dispatchers.IO) { downloader.deleteAll(reciter) }

    fun downloadState(reciter: Reciter): DownloadState = downloader.state(reciter)
    fun observeDownload(reciter: Reciter): StateFlow<DownloadState> = downloader.observeState(reciter)

    init {
        viewModelScope.launch {
            _speed.value = settings.playbackSpeed.first().coerceIn(0.5f, 2.0f)
        }
        viewModelScope.launch {
            network.connectivity.collect { online ->
                val wasOffline = !_isOnline.value
                _isOnline.value = online
                if (online && wasOffline) {
                    val c = controller
                    if (c != null && c.playbackState == Player.STATE_IDLE && _miniVisible.value) {
                        play(_surahNumber.value, startPositionMs = _position.value)
                    }
                }
            }
        }
        connectController()
    }

    private fun connectController() {
        val context = getApplication<Application>()
        val token = SessionToken(
            context,
            ComponentName(context, QuranPlaybackService::class.java),
        )
        val future = MediaController.Builder(context, token).buildAsync()
        controllerFuture = future
        future.addListener(
            {
                try {
                    val c = future.get()
                    controller = c
                    attachListener(c)
                    _isPlaying.value = c.isPlaying
                    _duration.value = c.duration.coerceAtLeast(0L).toInt()
                    _position.value = c.currentPosition.coerceAtLeast(0L).toInt()
                    if (c.mediaItemCount > 0) {
                        _miniVisible.value = true
                        c.currentMediaItem?.mediaId?.toIntOrNull()?.let { _surahNumber.value = it }
                    }
                    if (c.isPlaying) startProgress()
                } catch (e: Exception) {
                    if (e !is CancellationException && e.cause !is CancellationException) {
                        viewModelScope.launch { _error.emit("تعذر الاتصال بخدمة التشغيل") }
                    }
                }
            },
            ListenableFutures.directExecutor,
        )
    }

    private fun attachListener(player: MediaController) {
        playerListener?.let { player.removeListener(it) }
        val listener = object : Player.Listener {
            override fun onPlaybackStateChanged(state: Int) {
                when (state) {
                    Player.STATE_BUFFERING -> _isPreparing.value = true
                    Player.STATE_READY -> {
                        _isPreparing.value = false
                        _duration.value = player.duration.coerceAtLeast(0L).toInt()
                    }
                    Player.STATE_ENDED -> {
                        _isPreparing.value = false
                        _isPlaying.value = false
                        _position.value = 0
                        stopProgress()
                    }
                    Player.STATE_IDLE -> _isPreparing.value = false
                }
            }

            override fun onIsPlayingChanged(isPlaying: Boolean) {
                _isPlaying.value = isPlaying
                if (isPlaying) {
                    _isPreparing.value = false
                    startProgress()
                } else {
                    stopProgress()
                    persistPosition()
                }
            }

            override fun onPlayerError(error: PlaybackException) {
                _isPreparing.value = false
                _isPlaying.value = false
                stopProgress()
                // فشل تشغيل ملف آية من تتابع الآيات:
                // إن وُجد مقطع تالٍ نتجاوز المعطوب ونواصل التلاوة، وإلا نسقط لتشغيل السورة كاملة
                val verseId = player.currentMediaItem?.mediaId
                if (verseId != null && verseId.startsWith(VERSE_MEDIA_ID_PREFIX)) {
                    val surah = verseId.removePrefix(VERSE_MEDIA_ID_PREFIX)
                        .substringBefore(':').toIntOrNull()
                    if (surah != null) {
                        if (player.hasNextMediaItem()) {
                            viewModelScope.launch {
                                _message.emit("تعذّر تشغيل إحدى الآيات — تُتابع التلاوة من الآية التالية")
                            }
                            runCatching {
                                player.seekToNextMediaItem()
                                player.prepare()
                                player.play()
                            }
                        } else {
                            viewModelScope.launch {
                                _message.emit("تعذّر تشغيل ملف الآية — تُشغّل السورة من بدايتها")
                            }
                            play(surah)
                        }
                        return
                    }
                }
                val msg = when {
                    !network.isOnline -> "لا يوجد اتصال بالإنترنت — شغّل تلاوة منزّلة أو أعد الاتصال"
                    error.errorCode == PlaybackException.ERROR_CODE_IO_FILE_NOT_FOUND ||
                        error.errorCode == PlaybackException.ERROR_CODE_IO_BAD_HTTP_STATUS ->
                        "التلاوة غير متاحة على الخادم — جرّب قارئاً آخر"
                    error.errorCode == PlaybackException.ERROR_CODE_IO_NETWORK_CONNECTION_FAILED ||
                        error.errorCode == PlaybackException.ERROR_CODE_IO_NETWORK_CONNECTION_TIMEOUT ->
                        "انقطع الاتصال بالشبكة أثناء التشغيل"
                    else -> NetworkMonitor.describeError(error)
                }
                viewModelScope.launch { _error.emit(msg) }
            }

            override fun onMediaItemTransition(mediaItem: MediaItem?, reason: Int) {
                val id = mediaItem?.mediaId ?: return
                // مقاطع الآيات المتتابعة (verse:سورة:آية): نحدّث رقم السورة المعروضة وهي
                // تنتقل تلقائيًا من آية للتالية ومن سورة للتالية، دون مقاطعة التشغيل
                if (id.startsWith(VERSE_MEDIA_ID_PREFIX)) {
                    id.removePrefix(VERSE_MEDIA_ID_PREFIX)
                        .substringBefore(':').toIntOrNull()?.let { s ->
                            _surahNumber.value = s
                            _position.value = 0
                            _duration.value = player.duration.coerceAtLeast(0L).toInt()
                            viewModelScope.launch { settings.savePlayback(s, 0) }
                        }
                    return
                }
                id.toIntOrNull()?.let { s ->
                    _surahNumber.value = s
                    _position.value = 0
                    _duration.value = player.duration.coerceAtLeast(0L).toInt()
                    viewModelScope.launch { settings.savePlayback(s, 0) }
                }
            }
        }
        playerListener = listener
        player.addListener(listener)
    }

    private suspend fun awaitController(): MediaController? {
        val existing = controller
        if (existing != null) return existing
        val future = controllerFuture ?: run {
            connectController()
            controllerFuture
        } ?: return null
        return try {
            suspendCancellableCoroutine { cont ->
                future.addListener(
                    {
                        try {
                            if (cont.isActive) cont.resume(future.get())
                        } catch (e: Exception) {
                            if (cont.isActive) cont.resumeWithException(e)
                        }
                    },
                    ListenableFutures.directExecutor,
                )
                cont.invokeOnCancellation { }
            }.also {
                controller = it
                attachListener(it)
            }
        } catch (_: Exception) {
            null
        }
    }

    fun loadReciters() {
        viewModelScope.launch {
            if (_reciters.value.isNotEmpty()) return@launch
            val list = runCatching { app.quranRepository.getReciters() }.getOrDefault(emptyList())
            _reciters.value = list
            val savedId = settings.defaultReciter.first()
            val preferred = list.firstOrNull { savedId > 0 && it.id == savedId }
                ?: list.firstOrNull {
                    it.nameAr.contains("فارس عباد") ||
                        it.nameEn.contains("Fares", true) ||
                        it.nameEn.contains("Abbad", true)
                }
                ?: list.firstOrNull {
                    it.nameAr.contains("ياسر") ||
                        it.nameEn.contains("Yasser", true) ||
                        it.nameEn.contains("Dosari", true)
                }
                ?: list.firstOrNull {
                    it.nameAr.contains("عبد الباسط") || it.nameEn.contains("Abdul Basit", true)
                }
                ?: list.firstOrNull()

            if (_currentReciter.value == null) {
                _currentReciter.value = preferred
                if (savedId <= 0 && preferred != null) settings.setDefaultReciter(preferred.id)
            }

            val lastS = settings.lastPlayedSurah.first()
            _surahNumber.value = lastS.coerceIn(1, 114)

            if (list.isNotEmpty()) downloader.syncWithStorage(list)

            // تجهيز قائمة التشغيل مسبقاً حتى يكون أول تشغيل فورياً
            _currentReciter.value?.let { r ->
                launch(Dispatchers.IO) { runCatching { buildPlaylist(r) } }
            }
        }
    }

    fun syncAudioFiles() = refreshDownloadIndex()

    fun refreshDownloadIndex() {
        viewModelScope.launch {
            val list = _reciters.value
            if (list.isNotEmpty()) downloader.rebuildIndex(list) else downloader.rebuildIndex()
        }
    }

    /**
     * تغيير القارئ النشط.
     *
     * @param autoPlay عند `true` (من المشغّل/نافذة اختيار القارئ) يُستأنف التشغيل بالقارئ الجديد
     *        إن كان المشغّل ظاهرًا أو يعمل. عند `false` (مثل تصفّح شاشة التنزيلات) لا يبدأ أي صوت
     *        من تلقاء نفسه: إن كان هناك تشغيل جارٍ فعليًا يُستبدل القارئ فيه فقط (للاتساق مع المشغّل المصغّر)،
     *        وإلا تُجهّز قائمة التشغيل في الخلفية دون صوت.
     */
    fun setReciter(reciter: Reciter, persist: Boolean = true, autoPlay: Boolean = true) {
        val wasPlaying = _isPlaying.value
        val surah = _surahNumber.value
        _currentReciter.value = reciter
        if (persist) viewModelScope.launch { settings.setDefaultReciter(reciter.id) }
        val shouldPlay = if (autoPlay) (wasPlaying || _miniVisible.value) else wasPlaying
        if (shouldPlay) {
            play(surah, reciter)
        } else {
            // لا تشغيل تلقائي: إن كان المشغّل متوقفًا وقائمته لقارئ آخر، تُحمّل قائمة القارئ الجديد
            // متوقفة عند نفس السورة حتى يعكس المشغّل المصغّر القارئ المختار دون أن يبدأ الصوت.
            viewModelScope.launch(Dispatchers.IO) {
                runCatching {
                    val items = buildPlaylist(reciter)
                    if (_miniVisible.value && !_isPlaying.value) {
                        withContext(Dispatchers.Main) {
                            val c = controller
                            if (c != null && !c.isPlaying) {
                                val version = downloader.catalogVersion.value
                                runCatching {
                                    // إيقاف كامل (IDLE) ثم استبدال القائمة دون prepare: لا تخزين مؤقت ولا شبكة
                                    // حتى يضغط المستخدم «تشغيل» بنفسه (togglePlayPause يجهّز عند IDLE).
                                    c.stop()
                                    c.setMediaItems(items, (surah - 1).coerceIn(0, 113), 0L)
                                    loadedReciterId = reciter.id
                                    loadedVersion = version
                                    _position.value = 0
                                    _isPreparing.value = false
                                }
                            }
                        }
                    }
                }
            }
        }
    }

    fun toggleFavReciter(id: Int) {
        viewModelScope.launch { settings.toggleFavReciter(id) }
    }

    /** تبديل تفضيل سورة محدّدة للقارئ المحدّد (وليس القارئ نفسه). */
    fun toggleFavRecitation(reciterId: Int, surahNumber: Int) {
        viewModelScope.launch {
            val nowFav = settings.toggleFavRecitation(reciterId, surahNumber)
            val name = app.quranRepository.surahNameOf(surahNumber).ifBlank { "$surahNumber" }
            _message.emit(
                if (nowFav) "تمت إضافة سورة $name إلى التلاوات المفضّلة"
                else "تمت إزالة سورة $name من التلاوات المفضّلة",
            )
        }
    }

    fun removeFavRecitation(reciterId: Int, surahNumber: Int) {
        viewModelScope.launch { settings.removeFavRecitation(reciterId, surahNumber) }
    }

    /** البحث عن قارئ بالمعرّف من القائمة المحمّلة أو الفهرس المدمج. */
    fun reciterById(id: Int): Reciter? =
        _reciters.value.firstOrNull { it.id == id } ?: com.josephlawyer.app.library.quran.data.ReciterCatalog.byId[id]

    fun setSpeed(value: Float, persist: Boolean = true) {
        val s = value.coerceIn(0.5f, 2.0f)
        _speed.value = s
        if (persist) viewModelScope.launch { settings.setPlaybackSpeed(s) }
        runCatching { controller?.playbackParameters = PlaybackParameters(s) }
    }

    /** بناء قائمة التشغيل مع تخزينها مؤقتاً لتفادي إعادة البناء عند كل تشغيل. */
    private suspend fun buildPlaylist(r: Reciter): List<MediaItem> = withContext(Dispatchers.IO) {
        downloader.awaitIndex()
        val version = downloader.catalogVersion.value
        if (cachedPlaylistReciterId == r.id && cachedPlaylistVersion == version && cachedPlaylist.size == 114) {
            return@withContext cachedPlaylist
        }
        val items = (1..114).map { s ->
            val surahName = app.quranRepository.surahNameOf(s).ifBlank { "سورة $s" }
            val metadata = MediaMetadata.Builder()
                .setTitle(surahName)
                .setArtist(r.nameAr)
                .setAlbumTitle(r.rewayaAr)
                .setDisplayTitle(surahName)
                .setSubtitle(r.nameAr)
                .setMediaType(MediaMetadata.MEDIA_TYPE_MUSIC)
                .setIsPlayable(true)
                .build()
            val local = downloader.localUri(r, s)
            val uri = local ?: Uri.parse(r.audioUrl(s))
            MediaItem.Builder()
                .setUri(uri)
                .setMediaId(s.toString())
                .setMediaMetadata(metadata)
                .build()
        }
        cachedPlaylist = items
        cachedPlaylistReciterId = r.id
        cachedPlaylistVersion = version
        items
    }

    /**
     * تشغيل تلاوة متتابعة تبدأ من آية محددة إن توفرت ملفات الآيات لدى القارئ الحالي
     * على خادم الآيات (`verse.mp3quran.net`): تُشغَّل الآية ثم تنتقل التلاوة تلقائيًا
     * إلى الآيات التالية بالتتابع حتى نهاية السورة ثم السور التي تليها دون توقف.
     * وإن لم تتوفر ملفات الآيات للقارئ (أو تعذّر الاتصال) يسقط آمناً لتشغيل السورة كاملة
     * مع رسالة توضيحية.
     */
    fun playVerse(surah: Int, ayah: Int) {
        val r = _currentReciter.value ?: run {
            viewModelScope.launch {
                _error.emit("قائمة القراء غير متاحة — نزّل المصحف وتأكد من الاتصال")
            }
            return
        }
        val clampedSurah = surah.coerceIn(1, 114)
        val url = r.verseAudioUrl(clampedSurah, ayah)
        if (url == null) {
            // لا تتوفر ملفات آيات لهذا القارئ — تشغيل السورة كاملة
            viewModelScope.launch {
                _message.emit("ملفات الآيات غير متوفرة للقارئ ${r.nameAr} — تُشغّل السورة كاملة")
            }
            play(clampedSurah, r)
            return
        }
        if (!network.isOnline) {
            // ملفات الآيات تتطلب اتصالاً — مع وجود نسخة محلية للسورة تُشغّل السورة
            viewModelScope.launch {
                _message.emit("تشغيل الآية المفردة يتطلب اتصالاً بالإنترنت — تُشغّل السورة كاملة")
            }
            play(clampedSurah, r)
            return
        }

        _surahNumber.value = clampedSurah
        _miniVisible.value = true
        _isPreparing.value = true

        viewModelScope.launch {
            val c = awaitController()
            if (c == null) {
                _isPreparing.value = false
                _error.emit("تعذر بدء خدمة التشغيل في الخلفية")
                return@launch
            }
            // تحقق سريع من توفر ملف الآية قبل التشغيل (بعض الآيات قد تنقص)
            val available = withContext(Dispatchers.IO) { isUrlAvailable(url) }
            if (!available) {
                _isPreparing.value = false
                _message.emit("ملف هذه الآية غير متوفر على الخادم — تُشغّل السورة كاملة")
                play(clampedSurah, r)
                return@launch
            }

            val surahName = app.quranRepository.surahNameOf(clampedSurah).ifBlank { "سورة $clampedSurah" }
            // عدد آيات السورة: من الفهرس المحمّل، وإلا من الجدول الثابت المدمج (حفص — مطابق للقاعدة)
            val totalAyahs = app.quranRepository.cachedSurah(clampedSurah)?.versesCount
                ?: com.josephlawyer.app.library.quran.data.QuranStructure.HAFS_VERSE_COUNTS.getOrNull(clampedSurah - 1)
                ?: ayah

            // تشغيل الآيات بالتتابع: من الآية المختارة حتى نهاية السورة آيةً آية،
            // ثم تُستكمل تلقائيًا بالسور التالية كاملةً (قائمة الـ١١٤ سورة تستفيد
            // من النسخ المنزّلة عند توفرها) — فلا تتوقف التلاوة عند انتهاء الآية.
            val items = ArrayList<MediaItem>((totalAyahs - ayah + 1).coerceAtLeast(1) + (114 - clampedSurah))
            for (a in ayah..totalAyahs) {
                val verseUrl = r.verseAudioUrl(clampedSurah, a) ?: break
                val verseMetadata = MediaMetadata.Builder()
                    .setTitle("سورة $surahName — الآية $a")
                    .setArtist(r.nameAr)
                    .setAlbumTitle(r.rewayaAr)
                    .setDisplayTitle("سورة $surahName — الآية $a")
                    .setSubtitle(r.nameAr)
                    .setMediaType(MediaMetadata.MEDIA_TYPE_MUSIC)
                    .setIsPlayable(true)
                    .build()
                items += MediaItem.Builder()
                    .setUri(Uri.parse(verseUrl))
                    .setMediaId("$VERSE_MEDIA_ID_PREFIX$clampedSurah:$a")
                    .setMediaMetadata(verseMetadata)
                    .build()
            }
            if (clampedSurah < 114) {
                val surahItems = buildPlaylist(r)
                for (s in (clampedSurah + 1)..114) {
                    surahItems.getOrNull(s - 1)?.let { items += it }
                }
            }

            try {
                c.playbackParameters = PlaybackParameters(_speed.value)
                c.repeatMode = Player.REPEAT_MODE_OFF
                c.shuffleModeEnabled = false
                c.setMediaItems(items, 0, 0L)
                c.prepare()
                c.play()
                // القائمة المحمّلة الآن ليست قائمة الـ١١٤ سورة — يُعاد بناؤها عند أول تشغيل سورة
                loadedReciterId = -1
                loadedVersion = -1L
                _position.value = 0
                startProgress()
            } catch (e: Exception) {
                _isPreparing.value = false
                _error.emit(NetworkMonitor.describeError(e))
            }
        }
    }

    /** فحص توفر رابط بطلب HEAD خفيف (مهلة قصيرة، يتبع إعادة التوجيه). */
    private fun isUrlAvailable(url: String): Boolean = runCatching {
        val connection = URL(url).openConnection() as HttpURLConnection
        try {
            connection.requestMethod = "HEAD"
            connection.connectTimeout = 6_000
            connection.readTimeout = 6_000
            connection.instanceFollowRedirects = true
            connection.setRequestProperty("User-Agent", "QuranHadith/1.0 (Android)")
            connection.responseCode in 200..299
        } finally {
            connection.disconnect()
        }
    }.getOrDefault(false)

    fun play(surah: Int, reciter: Reciter? = _currentReciter.value, startPositionMs: Int = 0) {
        val r = reciter ?: run {
            viewModelScope.launch {
                _error.emit("قائمة القراء غير متاحة — نزّل المصحف وتأكد من الاتصال")
            }
            return
        }
        val clampedSurah = surah.coerceIn(1, 114)
        _currentReciter.value = r
        _surahNumber.value = clampedSurah
        _miniVisible.value = true
        _isPreparing.value = true

        viewModelScope.launch {
            val c = awaitController()
            if (c == null) {
                _isPreparing.value = false
                _error.emit("تعذر بدء خدمة التشغيل في الخلفية")
                return@launch
            }

            downloader.awaitIndex()
            val hasLocalCopy = downloader.hasLocal(r, clampedSurah)
            if (!hasLocalCopy && !network.isOnline) {
                _isPreparing.value = false
                _error.emit("لا يوجد اتصال بالإنترنت ولا توجد نسخة محلية من هذه السورة")
                return@launch
            }

            val version = downloader.catalogVersion.value
            val startIndex = (clampedSurah - 1).coerceIn(0, 113)

            try {
                c.playbackParameters = PlaybackParameters(_speed.value)
                c.repeatMode = if (_isRepeatSurah.value) Player.REPEAT_MODE_ONE else Player.REPEAT_MODE_OFF
                c.shuffleModeEnabled = _isShuffle.value

                val sameList = loadedReciterId == r.id &&
                    loadedVersion == version &&
                    c.mediaItemCount == 114

                if (sameList) {
                    // تبديل فوري داخل نفس القارئ — لا إعادة تحميل للقائمة
                    c.seekTo(startIndex, startPositionMs.toLong())
                    if (c.playbackState == Player.STATE_IDLE) c.prepare()
                    c.play()
                } else {
                    val items = buildPlaylist(r)
                    c.setMediaItems(items, startIndex, startPositionMs.toLong())
                    c.prepare()
                    c.play()
                    loadedReciterId = r.id
                    loadedVersion = version
                }
                if (startPositionMs > 0) _position.value = startPositionMs
                startProgress()
            } catch (e: Exception) {
                _isPreparing.value = false
                _error.emit(NetworkMonitor.describeError(e))
            }

            settings.savePlayback(clampedSurah, startPositionMs)
            settings.setDefaultReciter(r.id)
        }
    }

    fun togglePlayPause() {
        viewModelScope.launch {
            val c = awaitController()
            if (c == null || c.mediaItemCount == 0) {
                play(_surahNumber.value)
                return@launch
            }
            if (c.isPlaying) {
                c.pause()
                _isPlaying.value = false
                stopProgress()
                persistPosition()
            } else {
                c.playbackParameters = PlaybackParameters(_speed.value)
                if (c.playbackState == Player.STATE_IDLE) c.prepare()
                c.play()
                _isPlaying.value = true
                startProgress()
            }
        }
    }

    fun seekTo(ms: Int) {
        runCatching {
            controller?.seekTo(ms.coerceAtLeast(0).toLong())
            _position.value = ms
            persistPosition()
        }
    }

    fun toggleRepeatSurah() {
        _isRepeatSurah.value = !_isRepeatSurah.value
        runCatching {
            controller?.repeatMode =
                if (_isRepeatSurah.value) Player.REPEAT_MODE_ONE else Player.REPEAT_MODE_OFF
        }
    }

    fun toggleShuffle() {
        _isShuffle.value = !_isShuffle.value
        runCatching { controller?.shuffleModeEnabled = _isShuffle.value }
    }

    fun playRandomSurah() {
        val current = _surahNumber.value
        val candidates = (1..114).filter { it != current }
        play(candidates.randomOrNull() ?: 1)
    }

    fun playNext() {
        val c = controller
        if (c != null && c.mediaItemCount > 0) {
            _isPreparing.value = true
            if (c.hasNextMediaItem()) c.seekToNextMediaItem() else c.seekTo(0, 0L)
            c.play()
            startProgress()
            return
        }
        play((_surahNumber.value + 1).let { if (it > 114) 1 else it })
    }

    fun playPrev() {
        val c = controller
        if (c != null && c.mediaItemCount > 0) {
            _isPreparing.value = true
            if (c.hasPreviousMediaItem()) c.seekToPreviousMediaItem() else c.seekTo(c.mediaItemCount - 1, 0L)
            c.play()
            startProgress()
            return
        }
        play((_surahNumber.value - 1).let { if (it < 1) 114 else it })
    }

    fun hideMini() {
        _miniVisible.value = false
        stop()
    }

    fun stop() {
        persistPosition()
        stopProgress()
        runCatching {
            controller?.stop()
            controller?.clearMediaItems()
        }
        loadedReciterId = -1
        loadedVersion = -1L
        _isPlaying.value = false
        _isPreparing.value = false
        _position.value = 0
    }

    private fun startProgress() {
        if (progressJob?.isActive == true) return
        progressJob = viewModelScope.launch {
            while (isActive) {
                val p = controller
                if (p == null) break
                if (p.isPlaying) {
                    _position.value = p.currentPosition.coerceAtLeast(0L).toInt()
                    val d = p.duration
                    if (d > 0L) _duration.value = d.toInt()
                } else if (p.playbackState != Player.STATE_BUFFERING) {
                    break
                }
                delay(PROGRESS_TICK_MS)
            }
            progressJob = null
        }
    }

    private fun stopProgress() {
        progressJob?.cancel()
        progressJob = null
    }

    private fun persistPosition() {
        val s = _surahNumber.value
        val p = _position.value
        viewModelScope.launch { settings.savePlayback(s, p) }
    }

    override fun onCleared() {
        persistPosition()
        stopProgress()
        playerListener?.let { listener -> controller?.removeListener(listener) }
        controllerFuture?.let { MediaController.releaseFuture(it) }
        controller = null
        super.onCleared()
    }

    private companion object {
        const val PROGRESS_TICK_MS = 500L

        /** بادئة معرّف مقطع الآية المفردة داخل المشغّل: `verse:سورة:آية` */
        const val VERSE_MEDIA_ID_PREFIX = "verse:"
    }
}
