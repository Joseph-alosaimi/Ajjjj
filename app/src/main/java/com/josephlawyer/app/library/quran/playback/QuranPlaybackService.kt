package com.josephlawyer.app.library.quran.playback

import android.app.PendingIntent
import android.content.Intent
import android.os.Bundle
import android.view.KeyEvent
import android.view.View
import androidx.annotation.OptIn
import androidx.media3.common.AudioAttributes
import androidx.media3.common.C
import androidx.media3.common.Player
import androidx.media3.common.util.UnstableApi
import androidx.media3.datasource.DefaultDataSource
import androidx.media3.datasource.DefaultHttpDataSource
import androidx.media3.exoplayer.DefaultLoadControl
import androidx.media3.exoplayer.ExoPlayer
import androidx.media3.exoplayer.source.DefaultMediaSourceFactory
import androidx.media3.session.CommandButton
import androidx.media3.session.MediaSession
import androidx.media3.session.MediaSessionService
import androidx.media3.session.SessionCommand
import androidx.media3.session.SessionResult
import com.google.common.util.concurrent.ListenableFuture
import com.josephlawyer.app.library.quran.util.ListenableFutures
import com.josephlawyer.app.MainActivity
import com.josephlawyer.app.R

/**
 * خدمة تشغيل التلاوة في الخلفية عبر Media3 MediaSessionService.
 * تُظهر إشعار وسائط يدعم: السابق ⏮ ، تشغيل/إيقاف ، التالي ⏭ ، وزر الإغلاق ✕.
 *
 * ترتيب أزرار التالي/السابق في الإشعار:
 *  • أزرار التالي/السابق في الإشعار أزرار مخصّصة (وليست أوامر المشغّل القياسية) حتى نتحكّم
 *    في شكلها وموضعها: الزر الأيمن دائمًا = السورة التالية، والزر الأيسر = السورة السابقة،
 *    سواء كان اتجاه النظام عربيًا (RTL) أو لاتينيًا (LTR).
 *  • أزرار سماعة الرأس (التالي/السابق) تُعالَج مباشرة في onMediaButtonEvent وتبقى بوظيفتها الطبيعية.
 *  • متحكّم التطبيق نفسه (MediaController داخل التطبيق) يحتفظ بكل أوامر المشغّل كما هي.
 */
@OptIn(UnstableApi::class)
class QuranPlaybackService : MediaSessionService() {

    private var mediaSession: MediaSession? = null

    override fun onCreate() {
        super.onCreate()

        val audioAttributes = AudioAttributes.Builder()
            .setUsage(C.USAGE_MEDIA)
            .setContentType(C.AUDIO_CONTENT_TYPE_SPEECH)
            .build()

        // مصدر بيانات HTTP متين: يتبع إعادة التوجيه بين http/https (خوادم mp3quran
        // تعيد التوجيه كثيراً) مع مهلات واقعية، ويدعم ملفات file:// المحلية.
        val httpFactory = DefaultHttpDataSource.Factory()
            .setUserAgent("QuranHadith/1.0 (Android)")
            .setConnectTimeoutMs(20_000)
            .setReadTimeoutMs(30_000)
            .setAllowCrossProtocolRedirects(true)
            .setKeepPostFor302Redirects(true)

        val dataSourceFactory = DefaultDataSource.Factory(this, httpFactory)

        // مخزن مؤقت أكبر لتلاوات طويلة عبر الشبكة → تشغيل أسرع وأقل تقطيعاً.
        val loadControl = DefaultLoadControl.Builder()
            .setBufferDurationsMs(
                /* minBufferMs = */ 30_000,
                /* maxBufferMs = */ 120_000,
                /* bufferForPlaybackMs = */ 1_500,
                /* bufferForPlaybackAfterRebufferMs = */ 3_000,
            )
            .setPrioritizeTimeOverSizeThresholds(true)
            .build()

        val player = ExoPlayer.Builder(this)
            .setAudioAttributes(audioAttributes, /* handleAudioFocus= */ true)
            .setHandleAudioBecomingNoisy(true)
            .setMediaSourceFactory(DefaultMediaSourceFactory(dataSourceFactory))
            .setLoadControl(loadControl)
            .setSeekBackIncrementMs(10_000)
            .setSeekForwardIncrementMs(10_000)
            .build()
            .apply { setWakeMode(C.WAKE_MODE_NETWORK) }

        val sessionActivity = PendingIntent.getActivity(
            this,
            0,
            Intent(this, MainActivity::class.java).apply {
                flags = Intent.FLAG_ACTIVITY_SINGLE_TOP or Intent.FLAG_ACTIVITY_CLEAR_TOP
            },
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
        )

        mediaSession = MediaSession.Builder(this, player)
            .setSessionActivity(sessionActivity)
            .setId("quran_hadith_session")
            .setCustomLayout(notificationLayout())
            .setCallback(SessionCallback())
            .build()
    }

    /** هل اتجاه النظام من اليمين إلى اليسار؟ (يُحدّد ترتيب الأزرار داخل صف الإشعار). */
    private fun isSystemRtl(): Boolean =
        resources.configuration.layoutDirection == View.LAYOUT_DIRECTION_RTL

    /**
     * أزرار الإشعار المخصّصة. صف الأزرار في إشعار أندرويد يُرسم من اليسار إلى اليمين في LTR
     * ويُعكس في RTL، لذلك نرتّب القائمة بحيث يكون «التالي» دائمًا على اليمين و«السابق» على اليسار.
     */
    private fun notificationLayout(): List<CommandButton> {
        val nextButton = CommandButton.Builder()
            .setDisplayName(getString(R.string.quran_next_surah))
            .setIconResId(R.drawable.ic_media_next)
            .setSessionCommand(SessionCommand(ACTION_NEXT_SURAH, Bundle.EMPTY))
            .build()

        val prevButton = CommandButton.Builder()
            .setDisplayName(getString(R.string.quran_prev_surah))
            .setIconResId(R.drawable.ic_media_prev)
            .setSessionCommand(SessionCommand(ACTION_PREV_SURAH, Bundle.EMPTY))
            .build()

        val closeButton = CommandButton.Builder()
            .setDisplayName(getString(R.string.quran_close))
            .setIconResId(R.drawable.ic_media_close)
            .setSessionCommand(SessionCommand(ACTION_CLOSE, Bundle.EMPTY))
            .build()

        // في RTL يُعكس الصف: أول عنصر يظهر على اليمين → نضع «التالي» أولًا.
        // في LTR أول عنصر يظهر على اليسار → نضع «السابق» أولًا.
        return if (isSystemRtl()) listOf(nextButton, prevButton, closeButton)
        else listOf(prevButton, nextButton, closeButton)
    }

    private fun skipToNextSurah(player: Player) {
        if (player.hasNextMediaItem()) player.seekToNextMediaItem() else player.seekTo(0, 0L)
    }

    private fun skipToPrevSurah(player: Player) {
        if (player.hasPreviousMediaItem()) player.seekToPreviousMediaItem()
        else if (player.mediaItemCount > 0) player.seekTo(player.mediaItemCount - 1, 0L)
    }

    /**
     * التحقق الأمني لاتصالات جلسة الوسائط (الخدمة `exported=true` ليصلها SystemUI
     * وأزرار الوسائط): يُقبل فقط التطبيق نفسه، ومتحكّم إشعار الوسائط، وSystemUI،
     * ومتحكّمات النظام الموثوقة (Android Auto/Automotive). أي متصل آخر يُرفض
     * فلا يستطيع أي تطبيق خارجي غير موثوق التحكم في التشغيل.
     */
    private fun isTrustedController(
        session: MediaSession,
        controller: MediaSession.ControllerInfo,
    ): Boolean =
        controller.packageName == packageName ||
            session.isMediaNotificationController(controller) ||
            session.isAutomotiveController(controller) ||
            session.isAutoCompanionController(controller) ||
            controller.packageName == "com.android.systemui"

    private inner class SessionCallback : MediaSession.Callback {
        override fun onConnect(
            session: MediaSession,
            controller: MediaSession.ControllerInfo,
        ): MediaSession.ConnectionResult {
            if (!isTrustedController(session, controller)) {
                return MediaSession.ConnectionResult.reject()
            }
            val sessionCommands = MediaSession.ConnectionResult.DEFAULT_SESSION_COMMANDS.buildUpon()
                .add(SessionCommand(ACTION_CLOSE, Bundle.EMPTY))
                .add(SessionCommand(ACTION_NEXT_SURAH, Bundle.EMPTY))
                .add(SessionCommand(ACTION_PREV_SURAH, Bundle.EMPTY))
                .build()

            if (session.isMediaNotificationController(controller)) {
                // متحكّم الإشعار/النظام: نُخفي أزرار التالي/السابق القياسية (التي يعكسها النظام
                // شكلًا ووظيفة في RTL) ونستبدلها بأزرارنا المخصّصة بالترتيب الصحيح.
                val playerCommands = MediaSession.ConnectionResult.DEFAULT_PLAYER_COMMANDS.buildUpon()
                    .removeAll(
                        Player.COMMAND_SEEK_TO_NEXT,
                        Player.COMMAND_SEEK_TO_NEXT_MEDIA_ITEM,
                        Player.COMMAND_SEEK_TO_PREVIOUS,
                        Player.COMMAND_SEEK_TO_PREVIOUS_MEDIA_ITEM,
                    )
                    .build()
                return MediaSession.ConnectionResult.AcceptedResultBuilder(session)
                    .setAvailableSessionCommands(sessionCommands)
                    .setAvailablePlayerCommands(playerCommands)
                    .setCustomLayout(notificationLayout())
                    .build()
            }

            return MediaSession.ConnectionResult.AcceptedResultBuilder(session)
                .setAvailableSessionCommands(sessionCommands)
                .build()
        }

        override fun onMediaButtonEvent(
            session: MediaSession,
            controllerInfo: MediaSession.ControllerInfo,
            intent: Intent,
        ): Boolean {
            // أزرار سماعة الرأس/البلوتوث: نُنفّذ التالي/السابق مباشرة على المشغّل
            // (لأن هذه الأوامر القياسية محجوبة عن متحكّم الإشعار).
            @Suppress("DEPRECATION")
            val keyEvent: KeyEvent? = intent.getParcelableExtra(Intent.EXTRA_KEY_EVENT)
            if (keyEvent == null || keyEvent.action != KeyEvent.ACTION_DOWN) return false
            return when (keyEvent.keyCode) {
                KeyEvent.KEYCODE_MEDIA_NEXT, KeyEvent.KEYCODE_MEDIA_SKIP_FORWARD -> {
                    skipToNextSurah(session.player)
                    true
                }
                KeyEvent.KEYCODE_MEDIA_PREVIOUS, KeyEvent.KEYCODE_MEDIA_SKIP_BACKWARD -> {
                    skipToPrevSurah(session.player)
                    true
                }
                else -> false
            }
        }

        override fun onCustomCommand(
            session: MediaSession,
            controller: MediaSession.ControllerInfo,
            customCommand: SessionCommand,
            args: Bundle,
        ): ListenableFuture<SessionResult> {
            when (customCommand.customAction) {
                ACTION_CLOSE -> {
                    val player = session.player
                    player.pause()
                    player.stop()
                    player.clearMediaItems()
                    stopSelf()
                    return ListenableFutures.immediate(SessionResult(SessionResult.RESULT_SUCCESS))
                }
                ACTION_NEXT_SURAH -> {
                    skipToNextSurah(session.player)
                    return ListenableFutures.immediate(SessionResult(SessionResult.RESULT_SUCCESS))
                }
                ACTION_PREV_SURAH -> {
                    skipToPrevSurah(session.player)
                    return ListenableFutures.immediate(SessionResult(SessionResult.RESULT_SUCCESS))
                }
            }
            return ListenableFutures.immediate(SessionResult(SessionResult.RESULT_ERROR_NOT_SUPPORTED))
        }
    }

    override fun onGetSession(controllerInfo: MediaSession.ControllerInfo): MediaSession? = mediaSession

    override fun onTaskRemoved(rootIntent: Intent?) {
        val player = mediaSession?.player
        if (player == null || !player.playWhenReady || player.mediaItemCount == 0) {
            stopSelf()
        }
        super.onTaskRemoved(rootIntent)
    }

    override fun onDestroy() {
        mediaSession?.run {
            player.release()
            release()
        }
        mediaSession = null
        super.onDestroy()
    }

    companion object {
        const val ACTION_CLOSE = "com.josephlawyer.app.library.action.CLOSE"
        const val ACTION_NEXT_SURAH = "com.josephlawyer.app.library.action.NEXT_SURAH"
        const val ACTION_PREV_SURAH = "com.josephlawyer.app.library.action.PREV_SURAH"
    }
}
