package com.adrian.minimallauncher.data

import android.content.Context
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import kotlinx.coroutines.flow.map

private val Context.usageStore by preferencesDataStore(name = "app_usage")

/** Time used by the limited apps. Only AppBlockService writes it; the launcher reads it to show what is locked. */
class UsageRepository(context: Context) {
    private val context: Context = context.applicationContext ?: context
    private val key = stringPreferencesKey("usage")

    val usage = this.context.usageStore.data.map { decodeUsage(it[key].orEmpty()) }

    suspend fun save(usage: Map<String, AppUsage>) {
        context.usageStore.edit { it[key] = encodeUsage(usage) }
    }
}

fun encodeUsage(usage: Map<String, AppUsage>): String =
    usage.entries.joinToString("|") { (pkg, u) -> "$pkg~${u.day}~${u.usedMs}~${u.sessionMs}~${u.lastAt}~${u.restUntil}" }

fun decodeUsage(text: String): Map<String, AppUsage> = text.split('|').mapNotNull { row ->
    val p = row.split('~')
    val n = p.drop(1).mapNotNull(String::toLongOrNull)
    if (p.size == 6 && n.size == 5) p[0] to AppUsage(n[0], n[1], n[2], n[3], n[4]) else null
}.toMap()
