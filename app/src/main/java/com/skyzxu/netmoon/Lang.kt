package com.skyzxu.netmoon

import android.content.Context
import android.content.res.Resources
import androidx.compose.runtime.*

var english by mutableStateOf(false)

fun loadLang(c: Context) {
    english = when (prefs(c).getInt("lang", 0)) {
        1 -> false
        2 -> true
        else -> Resources.getSystem().configuration.locales[0].language !in listOf("id", "in")
    }
}

fun tr(id: String, en: String) = if (english) en else id
