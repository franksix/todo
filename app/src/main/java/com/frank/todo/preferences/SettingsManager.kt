package com.frank.todo.preferences

import android.content.Context
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import kotlinx.coroutines.flow.map

val Context.dataStore by preferencesDataStore(name = "settings")

// 调整顺序：硬切、纯滑动、真实卡片、视差推移
enum class PageEffect(val title: String, val desc: String) {
    HARD_CUT("硬切", "松手瞬间切换，干脆利落"),
    NORMAL("纯滑动", "经典流畅的跟手体验"),
    CARD_STACK("真实卡片", "像抽卡一样堆叠"),
    PARALLAX("视差推移", "层次分明的空间感")
}

class SettingsManager(private val context: Context) {
    private val EFFECT_KEY = stringPreferencesKey("page_effect")

    // 如果用户还没有选过，默认使用“视差推移”（因为这是最惊艳的）
    val pageEffect = context.dataStore.data.map { prefs ->
        val saved = prefs[EFFECT_KEY]
        PageEffect.values().find { it.name == saved } ?: PageEffect.PARALLAX
    }

    suspend fun setPageEffect(effect: PageEffect) {
        context.dataStore.edit { prefs ->
            prefs[EFFECT_KEY] = effect.name
        }
    }
}