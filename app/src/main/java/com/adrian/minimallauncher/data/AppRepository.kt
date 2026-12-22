package com.adrian.minimallauncher.data

import android.content.Context
import android.content.Intent
import android.content.pm.ApplicationInfo
import android.content.pm.LauncherApps
import android.os.Process

/** An app the user picked by name; matched by known package or by its launcher label. */
private class CuratedApp(val names: List<String>, val packages: List<String> = emptyList(), val prefix: Boolean = false) {
    fun matches(packageName: String, label: String): Boolean {
        if (packageName in packages) return true
        val normalized = label.normalized()
        return names.any { name -> normalized == name || (prefix && normalized.startsWith(name)) }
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
        CuratedApp(listOf("stori"), listOf("com.storicard.stori")),
        CuratedApp(listOf("plata", "platacard"), listOf("card.plata.app")),
        CuratedApp(listOf("revolut"), listOf("com.revolut.revolut")),
        CuratedApp(listOf("bitso"), listOf("com.bitso.exchange", "com.bitso.wallet")),
        CuratedApp(listOf("dolarapp"), listOf("com.dolarapp")),
        CuratedApp(listOf("gbm", "gmb", "gbmhomebroker"), listOf("com.gbm.homebroker", "com.gbm.app")),
        CuratedApp(listOf("binance"), listOf("com.binance.dev")),
    )

    // Social/distracting apps treated as entertainment by default.
    private val distractingPackages = setOf(
        "com.instagram.android",
        "com.twitter.android",
        "com.facebook.katana",
        "com.zhiliaoapp.musically",
        "com.ss.android.ugc.trill",
        "com.reddit.frontpage",
        "tv.twitch.android.app",
    )

    // Everyday essential and utility apps (never distracting by default).
    private val essentialApps = listOf(
        CuratedApp(listOf("whatsapp"), listOf("com.whatsapp")),
        CuratedApp(emptyList(), listOf("com.samsung.android.app.notes")),
        CuratedApp(emptyList(), listOf("com.sec.android.gallery3d")),
        CuratedApp(emptyList(), listOf("com.sec.android.app.camera")),
        CuratedApp(emptyList(), listOf("com.android.chrome")),
        CuratedApp(emptyList(), listOf("com.samsung.android.calendar", "com.google.android.calendar")),
        CuratedApp(emptyList(), listOf("com.samsung.android.dialer", "com.google.android.dialer")),
        CuratedApp(listOf("clima", "weather", "eltiempo", "tiempo"), listOf("com.sec.android.daemonapp", "com.samsung.android.weather", "com.google.android.apps.weather"), prefix = true),
        CuratedApp(listOf("spotify"), listOf("com.spotify.music")),
        CuratedApp(listOf("outlook"), listOf("com.microsoft.office.outlook")),
        CuratedApp(listOf("maps", "googlemaps"), listOf("com.google.android.apps.maps")),
        CuratedApp(listOf("reloj", "clock"), listOf("com.sec.android.app.clockpackage", "com.google.android.deskclock")),
        CuratedApp(listOf("calculadora", "calculator"), listOf("com.sec.android.app.popupcalculator", "com.google.android.calculator")),
        CuratedApp(emptyList(), listOf("com.android.settings")),
    )

    // School, study, and document apps (never distracting by default).
    private val schoolApps = listOf(
        CuratedApp(listOf("classroom", "googleclassroom"), listOf("com.google.android.apps.classroom")),
        CuratedApp(listOf("canvas", "canvasstudent"), listOf("com.instructure.candroid"), prefix = true),
        CuratedApp(listOf("teams", "microsoftteams"), listOf("com.microsoft.teams")),
        CuratedApp(listOf("notion"), listOf("notion.id"), prefix = true),
        CuratedApp(listOf("drive", "googledrive"), listOf("com.google.android.apps.docs")),
        CuratedApp(listOf("documentos", "googledocs", "docs"), listOf("com.google.android.apps.docs.editors.docs")),
        CuratedApp(listOf("hojasdecalculo", "googlesheets", "sheets"), listOf("com.google.android.apps.docs.editors.sheets")),
        CuratedApp(listOf("presentaciones", "googleslides", "slides"), listOf("com.google.android.apps.docs.editors.slides")),
        CuratedApp(listOf("word", "microsoftword"), listOf("com.microsoft.office.word")),
        CuratedApp(listOf("excel", "microsoftexcel"), listOf("com.microsoft.office.excel")),
        CuratedApp(listOf("powerpoint", "microsoftpowerpoint"), listOf("com.microsoft.office.powerpoint")),
        CuratedApp(listOf("onenote", "microsoftonenote"), listOf("com.microsoft.office.onenote")),
        CuratedApp(listOf("microsoft365", "office"), listOf("com.microsoft.office.officehubrow")),
        CuratedApp(listOf("moodle"), listOf("com.moodle.moodlemobile"), prefix = true),
        CuratedApp(listOf("blackboard"), listOf("com.blackboard.android.bbstudent"), prefix = true),
        CuratedApp(listOf("duolingo"), listOf("com.duolingo")),
        CuratedApp(listOf("kahoot"), listOf("no.mobitroll.kahoot.android"), prefix = true),
        CuratedApp(listOf("quizlet"), listOf("com.quizlet.quizletandroid"), prefix = true),
        CuratedApp(listOf("zoom"), listOf("us.zoom.videomeetings"), prefix = true),
        CuratedApp(listOf("meet", "googlemeet"), listOf("com.google.android.apps.tachyon", "com.google.android.apps.meetings")),
        CuratedApp(listOf("acrobat", "adobereader"), listOf("com.adobe.reader"), prefix = true),
        CuratedApp(listOf("goodnotes"), emptyList(), prefix = true),
    )

    private val entertainmentApps = listOf(
        CuratedApp(listOf("netflix"), listOf("com.netflix.mediaclient")),
        CuratedApp(listOf("primevideo", "amazonprimevideo"), listOf("com.amazon.avod.thirdpartyclient")),
        CuratedApp(listOf("max", "hbomax"), listOf("com.wbd.stream", "com.hbo.hbonow")),
        CuratedApp(listOf("izzigo"), listOf("tv.mirada.iris.android.inspire.izzigo"), prefix = true),
        CuratedApp(listOf("loselegidos", "thechosen"), listOf("net.comeandsee.thechosen"), prefix = true),
        CuratedApp(listOf("appletv"), listOf("com.apple.atve.androidtv.appletv")),
        CuratedApp(listOf("disney", "disneyplus"), listOf("com.disney.disneyplus")),
        CuratedApp(listOf("vix"), listOf("com.univision.prendetv")),
        CuratedApp(listOf("crunchyroll"), listOf("com.crunchyroll.crunchyroid")),
        CuratedApp(listOf("foxone"), listOf("com.foxappy.astericmx"), prefix = true),
        CuratedApp(listOf("youtube"), listOf("com.google.android.youtube")),
        CuratedApp(listOf("instagram"), listOf("com.instagram.android")),
        CuratedApp(listOf("tiktok"), listOf("com.zhiliaoapp.musically", "com.ss.android.ugc.trill")),
        CuratedApp(listOf("x", "twitter"), listOf("com.twitter.android")),
        CuratedApp(listOf("facebook"), listOf("com.facebook.katana")),
        CuratedApp(listOf("reddit"), listOf("com.reddit.frontpage")),
        CuratedApp(listOf("twitch"), listOf("tv.twitch.android.app")),
    )

    private val gameApps = listOf(
        CuratedApp(listOf("ruleta"), listOf("com.kamagames.roulettist"), prefix = true),
        CuratedApp(listOf("pocketchess"), listOf("com.dkxqzbfkjt.pocketchess"), prefix = true),
        CuratedApp(listOf("amongus"), listOf("com.innersloth.spacemafia"), prefix = true),
        CuratedApp(listOf("blackjack"), listOf("com.tripledot.blackjack"), prefix = true),
        CuratedApp(listOf("nowifigames"), listOf("com.nebula.offlinegames"), prefix = true),
        CuratedApp(listOf("dartsclub"), listOf("com.boombitgames.Dartsy"), prefix = true),
        CuratedApp(listOf("nonogram", "nonogramcom"), listOf("com.easybrain.nonogram"), prefix = true),
        CuratedApp(listOf("brawlstar"), listOf("com.supercell.brawlstars"), prefix = true),
    )

    fun loadApps(): List<LauncherApp> {
        val pm = context.packageManager
        val intent = Intent(Intent.ACTION_MAIN).apply { addCategory(Intent.CATEGORY_LAUNCHER) }
        return pm.queryIntentActivities(intent, 0).mapNotNull { info ->
            val packageName = info.activityInfo.packageName
            if (packageName == context.packageName) return@mapNotNull null
            val label = info.loadLabel(pm).toString()
            val isSystemGame = info.activityInfo.applicationInfo?.category == ApplicationInfo.CATEGORY_GAME
            val (section, categoryId, order) = classify(packageName, label, isSystemGame)
            val app = LauncherApp(
                packageName = packageName,
                label = label,
                section = section,
                isEntertainment = section == AppSection.ENTERTAINMENT || section == AppSection.GAMES || packageName in distractingPackages,
                categoryId = categoryId,
            )
            app to order
        }.distinctBy { it.first.packageName }
            .sortedWith(compareBy({ it.second }, { it.first.label.lowercase() }))
            .map { it.first }
    }

    private fun classify(packageName: String, label: String, isSystemGame: Boolean): Triple<AppSection, String, Int> {
        vaultApps.indexOfFirst { it.matches(packageName, label) }.takeIf { it >= 0 }?.let {
            return Triple(AppSection.VAULT, "vault", it)
        }
        essentialApps.indexOfFirst { it.matches(packageName, label) }.takeIf { it >= 0 }?.let {
            return Triple(AppSection.ESSENTIAL, "apps", it)
        }
        schoolApps.indexOfFirst { it.matches(packageName, label) }.takeIf { it >= 0 }?.let {
            return Triple(AppSection.OTHER, "school", 100 + it)
        }
        entertainmentApps.indexOfFirst { it.matches(packageName, label) }.takeIf { it >= 0 }?.let {
            return Triple(AppSection.ENTERTAINMENT, "entertainment", 200 + it)
        }
        gameApps.indexOfFirst { it.matches(packageName, label) }.takeIf { it >= 0 }?.let {
            return Triple(AppSection.GAMES, "games", 300 + it)
        }
        if (isSystemGame) return Triple(AppSection.GAMES, "games", 400)
        return Triple(AppSection.OTHER, "all", Int.MAX_VALUE)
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
