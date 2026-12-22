package com.adrian.minimallauncher.ui

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import com.adrian.minimallauncher.data.LauncherSettings
import com.adrian.minimallauncher.feature.ModuleHeader
import com.adrian.minimallauncher.feature.ModuleSwitch
import com.adrian.minimallauncher.feature.SmallLabel

/** Which cities the world clock widget shows. */
@Composable
fun WorldClockSettings(
    settings: LauncherSettings,
    onUpdate: ((LauncherSettings) -> LauncherSettings) -> Unit,
    onBack: () -> Unit,
    modifier: Modifier = Modifier,
) {
    BackHandler(onBack = onBack)
    Column(modifier.fillMaxSize().padding(horizontal = 24.dp)) {
        ModuleHeader("RELOJ MUNDIAL", onBack, Modifier.padding(top = 8.dp))
        Column(Modifier.weight(1f).verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.spacedBy(12.dp)) {
            SmallLabel("LAS DOS PRIMERAS VAN EN EL WIDGET")
            WORLD_CITIES.forEach { city ->
                val position = settings.worldZones.indexOf(city.zone.id)
                Row(Modifier.fillMaxWidth().padding(vertical = 6.dp), verticalAlignment = Alignment.CenterVertically) {
                    Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                        Text(city.name, style = MaterialTheme.typography.bodyLarge)
                        SmallLabel(if (position in 0..1) "${city.code} · EN EL INICIO" else city.code)
                    }
                    // Newly added cities go to the end, so the order is the order they were picked.
                    ModuleSwitch(position >= 0, { add ->
                        onUpdate { s -> s.copy(worldZones = if (add) s.worldZones + city.zone.id else s.worldZones - city.zone.id) }
                    }, city.name)
                }
            }
        }
    }
}
