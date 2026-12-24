package com.adrian.minimallauncher.data

/**
 * The tab with the apps of the home screen. It is not a group: an app can be here and in its group at once.
 */
const val HOME_APPS = "apps"

/** Every app; also where the ones without a group stay. */
const val ALL_APPS = "all"

val DEFAULT_APP_CATEGORIES = listOf(
    AppCategory(HOME_APPS, "Esenciales", "estrella"),
    AppCategory("work", "Trabajo", "trabajo"),
    AppCategory("school", "Escuela", "escuela"),
    AppCategory("organize", "Organización", "pendientes"),
    AppCategory("ai", "IA", "chispa"),
    AppCategory("social", "Redes", "redes", isDistraction = true),
    AppCategory("entertainment", "Entretenimiento", "pantalla", isDistraction = true),
    AppCategory("music", "Música", "musica"),
    AppCategory("faith", "Fe", "cruz"),
    AppCategory("health", "Salud y casa", "salud"),
    AppCategory("shopping", "Compras", "bolsa"),
    AppCategory("travel", "Viajes", "avion"),
    AppCategory("city", "Ciudad", "ciudad"),
    AppCategory("camera", "Cámara", "camara"),
    AppCategory("sports", "Deportes", "balon"),
    AppCategory("games", "Juegos", "control", isDistraction = true),
    AppCategory("bets", "Apuestas", "dado", isDistraction = true),
    AppCategory("security", "Seguridad", "escudo"),
    AppCategory("system", "Sistema", "gear"),
    AppCategory(ALL_APPS, "Todas", "apps"),
)

/** Shown on the home screen until the user picks others. */
val DEFAULT_HOME_APPS = setOf(
    "com.whatsapp",
    "com.samsung.android.app.notes",
    "com.sec.android.gallery3d",
    "com.sec.android.app.camera",
    "com.android.chrome",
    "com.samsung.android.calendar",
    "com.google.android.calendar",
    "com.samsung.android.dialer",
    "com.google.android.dialer",
    "com.sec.android.daemonapp",
    "com.samsung.android.weather",
    "com.google.android.apps.weather",
    "com.spotify.music",
    "com.microsoft.office.outlook",
    "com.google.android.apps.maps",
    "com.sec.android.app.clockpackage",
    "com.google.android.deskclock",
    "com.sec.android.app.popupcalculator",
    "com.google.android.calculator",
    "com.android.settings",
)

/** The home screen of someone who had arranged it with the old groups ([oldGroups], by package). */
fun homeAppsFrom(oldGroups: Map<String, String>): Set<String> =
    DEFAULT_HOME_APPS - oldGroups.keys + oldGroups.filterValues { it == HOME_APPS }.keys

private val GROUP_PACKAGES = mapOf(
    "work" to """
        com.whatsapp com.google.android.gm com.microsoft.office.outlook com.microsoft.teams com.linkedin.android
        us.zoom.videomeetings com.github.android com.discord com.meetup com.microsoft.office.officehubrow
        com.google.android.apps.tachyon com.google.android.apps.meetings com.google.android.apps.messaging
        com.samsung.android.messaging com.samsung.android.dialer com.google.android.dialer com.samsung.android.app.contacts
    """,
    "school" to """
        com.instructure.candroid com.google.android.apps.classroom com.tec.mitecapp app.technit.movilidadtec
        daldev.android.gradehelper com.duolingo org.coursera.android com.getmimo com.microblink.photomath com.hrd.vocabulary
        com.rb.rocketbook com.moodle.moodlemobile com.blackboard.android.bbstudent no.mobitroll.kahoot.android
        com.quizlet.quizletandroid
    """,
    "organize" to """
        com.samsung.android.calendar com.google.android.calendar com.samsung.android.app.reminder com.samsung.android.app.notes
        com.google.android.apps.docs com.google.android.apps.photos com.google.android.apps.docs.editors.docs
        com.google.android.apps.docs.editors.sheets com.google.android.apps.docs.editors.slides com.google.android.keep
        notion.id com.cron.calendar com.canva.editor com.google.android.apps.books com.sec.android.app.myfiles
        com.microsoft.skydrive com.microsoft.office.word com.microsoft.office.excel com.microsoft.office.powerpoint
        com.microsoft.office.onenote com.adobe.reader com.todoist
    """,
    "ai" to """
        com.anthropic.claude com.openai.chatgpt com.google.android.apps.bard com.google.android.apps.labs.language.tailwind
        com.google.android.apps.googleassistant com.deepseek.chat com.abacusai.chatllm com.scaleup.chatai com.facebook.stella
    """,
    "social" to """
        com.instagram.android com.pinterest com.twitter.android com.facebook.katana com.zhiliaoapp.musically
        com.ss.android.ugc.trill com.reddit.frontpage
    """,
    "entertainment" to """
        com.google.android.youtube com.netflix.mediaclient com.wbd.stream com.hbo.hbonow com.amazon.avod.thirdpartyclient
        tv.mirada.iris.android.inspire.izzigo com.crunchyroll.crunchyroid com.univision.prendetv com.disney.disneyplus
        com.apple.atve.androidtv.appletv com.google.android.videos com.foxappy.astericmx tv.twitch.android.app
    """,
    "music" to """
        com.spotify.music com.google.android.apps.youtube.music com.sony.songpal.mdr com.sec.android.app.music
    """,
    "faith" to """
        com.sirma.mobile.bible.android net.comeandsee.thechosen app.hallow.android com.offline.bible
    """,
    "health" to """
        com.sec.android.app.shealth org.iggymedia.periodtracker com.samsung.android.oneconnect com.tuya.smartlife
        com.google.android.apps.chromecast.app com.amazon.dee.app com.steren.SterenRouter.app com.hrd.motivation
    """,
    "shopping" to """
        com.amazon.mShop.android.shopping com.mercadolibre com.grability.rappi com.shopify.arrive com.privalia.mex
        com.einnovation.temu com.cnfans.uniapp com.inditex.zara mx.com.liverpool.shoppingapp com.nike.omega com.adidas.app
        com.samsung.ecomm.global.gbr
    """,
    "travel" to """
        com.google.android.apps.maps com.ubercab com.didiglobal.passenger com.booking com.gm.despegar com.mobillium.airalo
        com.united.mobile.android com.google.android.apps.translate com.saily.android com.klook com.jinair.android
        jp.co.ana.anamile kr.airport.android.smartpass com.nhn.android.nmap sc.luup.luup com.wander.android
    """,
    "city" to """
        com.speedymovil.wire mx.gob.cdmx.adip.apps com.zion.mueveCiudad com.parcoapp com.ticketmaster.mobile.android.na
        com.tickpickllc.ceobrien.tickpick com.livement.livement
    """,
    "camera" to """
        com.sec.android.app.camera com.sec.android.gallery3d dji.mimo com.streamsoftinc.sony360ramobile com.lemon.lvoverseas
        com.google.ar.lens com.samsung.android.arzone com.samsung.android.aremojieditor
    """,
    "sports" to """
        com.sofascore.results de.motain.iliga com.mcentric.mcclient.FCBWorld com.majurfest.figuritas com.bitsports.fanidcol
    """,
    "games" to """
        com.supercell.brawlstars com.nebula.offlinegames com.easybrain.nonogram com.innersloth.spacemafia
        com.dkxqzbfkjt.pocketchess com.boombitgames.Dartsy com.samsung.android.game.gamehome
    """,
    "bets" to """
        mx.playdoit.app.android com.draftea com.quinielapro.app com.calientetv com.kamagames.roulettist com.tripledot.blackjack
    """,
    "security" to """
        com.google.android.apps.authenticator2 com.netiq.oathtoken
    """,
    "system" to """
        com.android.chrome com.android.settings com.android.vending com.android.stk2 com.google.android.googlequicksearchbox
        com.samsung.android.app.find com.sec.android.app.clockpackage com.google.android.deskclock com.sec.android.app.voicenote
        com.samsung.android.app.watchmanager com.sec.android.app.popupcalculator com.google.android.calculator
        com.sec.android.app.sbrowser com.samsung.android.goodlock com.samsung.android.voc com.samsung.android.app.tips
        com.samsung.android.app.spage com.sec.android.app.kidshome com.samsung.android.app.routines com.samsung.android.mdx
        com.samsung.knox.securefolder com.sec.android.app.samsungapps com.sec.android.easyMover com.sec.android.daemonapp
        com.samsung.android.weather com.google.android.apps.weather
    """,
)

private val GROUP_BY_PACKAGE: Map<String, String> = GROUP_PACKAGES.flatMap { (group, packages) ->
    packages.split(Regex("\\s+")).filter(String::isNotBlank).map { it to group }
}.toMap()

/** The group an app starts in; the user can move it to another one. */
fun defaultGroupOf(packageName: String, isGame: Boolean): String = GROUP_BY_PACKAGE[packageName] ?: when {
    isGame -> "games"
    // Web pages installed from Chrome.
    packageName.startsWith("org.chromium.webapk.") -> "system"
    else -> ALL_APPS
}
