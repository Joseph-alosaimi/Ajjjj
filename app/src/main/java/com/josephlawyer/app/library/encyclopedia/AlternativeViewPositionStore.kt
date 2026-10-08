package com.josephlawyer.app.library.encyclopedia

import android.content.Context
import android.content.SharedPreferences
import com.josephlawyer.app.MainApplication

/**
 * ذاكرة مواضع القراءة المحفوظة داخل التطبيق.
 * تُحفظ في SharedPreferences لضمان عدم ضياع موضع القراءة عند إغلاق الشاشة أو إعادة تشغيل التطبيق.
 */
object AlternativeViewPositionStore {
    data class Position(
        val firstVisibleItemIndex: Int = 0,
        val firstVisibleItemOffset: Int = 0,
    )

    private val positions = mutableMapOf<String, Position>()
    private var prefs: SharedPreferences? = null

    private fun getPrefs(): SharedPreferences? {
        if (prefs == null) {
            runCatching {
                prefs = MainApplication.instance.getSharedPreferences("alternative_reading_positions", Context.MODE_PRIVATE)
            }
        }
        return prefs
    }

    @Synchronized
    fun get(key: String): Position? {
        val cached = positions[key]
        if (cached != null) return cached
        val p = getPrefs() ?: return null
        val raw = p.getString(key, null) ?: return null
        val parts = raw.split(":")
        if (parts.size == 2) {
            val idx = parts[0].toIntOrNull() ?: 0
            val off = parts[1].toIntOrNull() ?: 0
            val pos = Position(idx, off)
            positions[key] = pos
            return pos
        }
        return null
    }

    @Synchronized
    fun put(key: String, position: Position) {
        positions[key] = position
        runCatching {
            getPrefs()?.edit()?.putString(key, "${position.firstVisibleItemIndex}:${position.firstVisibleItemOffset}")?.apply()
        }
    }

    @Synchronized
    fun clear() {
        positions.clear()
        runCatching {
            getPrefs()?.edit()?.clear()?.apply()
        }
    }
}
