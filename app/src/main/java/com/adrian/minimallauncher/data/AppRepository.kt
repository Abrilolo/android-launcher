package com.adrian.minimallauncher.data

import android.content.Context
import android.content.Intent
import android.content.pm.ApplicationInfo
import android.content.pm.LauncherApps
import android.os.Process

/** An app the user picked by name; matched by known package or by its launcher label. */
private class CuratedApp(val names: List<String>, val packages: List<String>) {
    fun matches(packageName: String, label: String): Boolean {
        if (packageName in packages) return true
        val normalized = label.normalized()
        return normalized in names
    }
}

private fun String.normalized() = lowercase().filter(Char::isLetterOrDigit)

class AppRepository(private val context: Context) {
    // Protected bank and financial vault apps
    private val vaultApps = listOf(
        CuratedApp(listOf("nu", "nubank"), listOf("com.nu.production")),
        CuratedApp(listOf("bbva", "bancomer"), listOf("com.bancomer.mbanking")),
        CuratedApp(listOf("mercadopago"), listOf("com.mercadopago.wallet")),
        CuratedApp(listOf("wallet", "googlewallet"), listOf("com.google.android.apps.walletnfcrel")),
        CuratedApp(listOf("samsungwallet"), listOf("com.samsung.android.spay")),
        CuratedApp(listOf("stori"), listOf("com.storicard.stori")),
        CuratedApp(listOf("plata", "platacard"), listOf("card.plata.app")),
        CuratedApp(listOf("revolut"), listOf("com.revolut.revolut")),
        CuratedApp(listOf("bitso"), listOf("com.bitso.exchange", "com.bitso.wallet")),
        CuratedApp(listOf("dolarapp"), listOf("com.dolarapp")),
        CuratedApp(listOf("gbm", "gmb", "gbmhomebroker"), listOf("com.gbm.homebroker", "com.gbm.app")),
        CuratedApp(listOf("binance"), listOf("com.binance.dev")),
    )

    fun loadApps(): List<LauncherApp> {
        val pm = context.packageManager
        val intent = Intent(Intent.ACTION_MAIN).apply { addCategory(Intent.CATEGORY_LAUNCHER) }
        return pm.queryIntentActivities(intent, 0).mapNotNull { info ->
            val packageName = info.activityInfo.packageName
            if (packageName == context.packageName) return@mapNotNull null
            val label = info.loadLabel(pm).toString()
            val isGame = info.activityInfo.applicationInfo?.category == ApplicationInfo.CATEGORY_GAME
            val vaultOrder = vaultApps.indexOfFirst { it.matches(packageName, label) }
            val isVault = vaultOrder >= 0
            LauncherApp(packageName, label, if (isVault) "vault" else defaultGroupOf(packageName, isGame), isVault) to vaultOrder
        }.distinctBy { it.first.packageName }
            .sortedWith(compareBy({ it.second }, { it.first.label.lowercase() }))
            .map { it.first }
    }

    fun openApp(packageName: String) {
        val launcherApps = context.getSystemService(LauncherApps::class.java)
        val activity = runCatching { launcherApps?.getActivityList(packageName, Process.myUserHandle())?.firstOrNull() }.getOrNull()
        if (launcherApps != null && activity != null && runCatching { launcherApps.startMainActivity(activity.componentName, Process.myUserHandle(), null, null) }.isSuccess) return
        context.packageManager.getLaunchIntentForPackage(packageName)?.let { intent ->
            intent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_RESET_TASK_IF_NEEDED)
            context.startActivity(intent)
        }
    }
}
