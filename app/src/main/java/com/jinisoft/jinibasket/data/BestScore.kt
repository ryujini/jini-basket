package com.jinisoft.jinibasket.data

import android.content.Context

/** 최고 기록을 폰에 저장합니다. */
class BestScore(context: Context) {

    private val prefs = context.applicationContext.getSharedPreferences(PREFS, Context.MODE_PRIVATE)

    val best: Int get() = prefs.getInt(KEY_BEST, 0)
    val bestCombo: Int get() = prefs.getInt(KEY_BEST_COMBO, 0)
    val plays: Int get() = prefs.getInt(KEY_PLAYS, 0)

    /** 새 기록이면 저장하고 true 를 돌려줍니다. */
    fun record(score: Int, combo: Int): Boolean {
        val isRecord = score > best
        prefs.edit().apply {
            if (isRecord) putInt(KEY_BEST, score)
            if (combo > bestCombo) putInt(KEY_BEST_COMBO, combo)
            putInt(KEY_PLAYS, plays + 1)
            apply()
        }
        return isRecord
    }

    private companion object {
        const val PREFS = "jini_basket"
        const val KEY_BEST = "best_score"
        const val KEY_BEST_COMBO = "best_combo"
        const val KEY_PLAYS = "plays"
    }
}
