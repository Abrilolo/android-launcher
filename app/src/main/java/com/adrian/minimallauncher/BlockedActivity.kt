package com.adrian.minimallauncher

import android.content.Context
import android.content.Intent
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.BackHandler
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.material3.Button
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.adrian.minimallauncher.data.BlockState
import com.adrian.minimallauncher.data.TrustedClock
import com.adrian.minimallauncher.ui.components.DotIcon
import com.adrian.minimallauncher.ui.components.DotIcons
import com.adrian.minimallauncher.ui.theme.LauncherTheme
import java.time.LocalDateTime
import java.time.format.DateTimeFormatter
import java.util.Locale

/** Covers an app that may not be used now and says why. The only way on is back home. */
class BlockedActivity : ComponentActivity() {
    private var shown by mutableStateOf(Triple("", "", ""))

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        read(intent)
        setContent {
            LauncherTheme {
                BackHandler(onBack = ::goHome)
                val (app, reason, until) = shown
                Column(
                    Modifier.fillMaxSize().background(MaterialTheme.colorScheme.background).safeDrawingPadding().padding(32.dp),
                    verticalArrangement = Arrangement.spacedBy(16.dp, Alignment.CenterVertically),
                    horizontalAlignment = Alignment.CenterHorizontally,
                ) {
                    DotIcon(DotIcons.candadoGrande, done = true, contentDescription = null, size = 96.dp)
                    Text(app, style = MaterialTheme.typography.headlineMedium, color = MaterialTheme.colorScheme.onSurface, textAlign = TextAlign.Center)
                    Text(reason, style = MaterialTheme.typography.bodyLarge, color = MaterialTheme.colorScheme.onSurface, textAlign = TextAlign.Center)
                    Text(until, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant, textAlign = TextAlign.Center)
                    Button(onClick = ::goHome, modifier = Modifier.padding(top = 16.dp).fillMaxWidth().heightIn(min = 52.dp)) { Text("Volver") }
                }
            }
        }
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        setIntent(intent)
        read(intent)
    }

    private fun read(intent: Intent) {
        shown = Triple(intent.getStringExtra(APP).orEmpty(), intent.getStringExtra(REASON).orEmpty(), intent.getStringExtra(UNTIL).orEmpty())
    }

    private fun goHome() {
        startActivity(Intent(Intent.ACTION_MAIN).addCategory(Intent.CATEGORY_HOME).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
        finish()
    }

    companion object {
        private const val APP = "app"
        private const val REASON = "reason"
        private const val UNTIL = "until"

        fun show(context: Context, packageName: String, state: BlockState) {
            val pm = context.packageManager
            val label = runCatching { pm.getApplicationLabel(pm.getApplicationInfo(packageName, 0)).toString() }.getOrDefault(packageName)
            val (reason, until) = when (state) {
                is BlockState.OutOfSchedule -> "No se permite en este horario" to "Disponible ${whenText(state.until)}"
                is BlockState.Resting -> "Ya pasaste el tiempo por ahora" to "Disponible ${whenText(state.until)}"
                BlockState.Spent -> "Ya pasaste el tiempo de hoy" to "Disponible mañana"
                BlockState.ServiceOff -> "No se puede contar su tiempo" to "Activa el bloqueo en Ajustes del launcher"
                BlockState.Guarded -> "El bloqueo está protegido" to "Para apagarlo, usa un cambio en Ajustes del launcher"
                BlockState.Open, BlockState.Hidden -> return
            }
            context.startActivity(
                Intent(context, BlockedActivity::class.java)
                    // NO_USER_ACTION keeps a video app from shrinking into a floating window when it is covered.
                    .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_NO_USER_ACTION or Intent.FLAG_ACTIVITY_NO_ANIMATION)
                    .putExtra(APP, label).putExtra(REASON, reason).putExtra(UNTIL, until),
            )
        }

        private fun whenText(at: LocalDateTime): String {
            val hour = at.format(DateTimeFormatter.ofPattern("HH:mm"))
            val today = TrustedClock.now().toLocalDate()
            return when (at.toLocalDate()) {
                today -> "a las $hour"
                today.plusDays(1) -> "mañana a las $hour"
                else -> at.format(DateTimeFormatter.ofPattern("EEEE", Locale.forLanguageTag("es"))) + " a las $hour"
            }
        }
    }
}
