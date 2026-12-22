package com.adrian.minimallauncher

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp
import com.adrian.minimallauncher.feature.*
import com.adrian.minimallauncher.ui.theme.LauncherTheme

/** Isolated native fixture: no database, no account access and no writes to user records. */
class DebugInteractionPreview : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        setContent { LauncherTheme {
            if (intent.getBooleanExtra("actions", false)) {
                Column(Modifier.fillMaxSize().background(Color.Black).safeDrawingPadding().verticalScroll(rememberScrollState()).padding(24.dp), verticalArrangement = Arrangement.spacedBy(24.dp)) {
                    Text("Acciones compartidas", style = MaterialTheme.typography.headlineMedium)
                    Text("Datos ficticios · controles de producción", color = ActionPalette.Secondary)
                    listOf("Finanzas" to "movimiento", "Comida" to "comida").forEach { (module, objectName) ->
                        Text(module, style = MaterialTheme.typography.titleLarge, color = ActionPalette.Edit)
                        RegisterButton("Registrar $objectName") {}
                        CommitButton("Registrar $objectName", Modifier.fillMaxWidth()) {}
                    }
                    CommitButton("Registrar comida", Modifier.fillMaxWidth(), enabled = false) {}
                    Row { AppIconAction("lapiz", "Editar", {}); AppIconAction("listo", "Confirmar", {}); AppIconAction("papelera", "Eliminar", {}) }
                    ModuleTextField("", {}, "Descripción", Modifier.fillMaxWidth())
                    TextButton(onClick = { finish() }) { Text("Terminar prueba") }
                }
                return@LauncherTheme
            }
            var query by rememberSaveable { mutableStateOf("") }
            var draft by rememberSaveable { mutableStateOf("") }
            var saved by rememberSaveable { mutableStateOf("") }
            var status by rememberSaveable { mutableStateOf("Sin cambios") }
            var askDelete by remember { mutableStateOf(false) }
            val exit = rememberEditorExit(draft != saved, { status = "Salida permitida"; draft = saved })
            Column(Modifier.fillMaxSize().background(Color.Black).safeDrawingPadding().imePadding()
                .verticalScroll(rememberScrollState()).padding(24.dp), verticalArrangement = Arrangement.spacedBy(18.dp)) {
                Text("Interacciones", style = MaterialTheme.typography.headlineLarge)
                Text("Datos ficticios · prueba de desarrollo", color = MaterialTheme.colorScheme.onSurfaceVariant)
                SearchField(query, { query = it }, Modifier.fillMaxWidth(), hint = "Buscar ejercicios")
                Text(if (query.isBlank()) "Todos los resultados" else "Filtro: $query")
                ModuleTextField(draft, { draft = it }, "Nombre", Modifier.fillMaxWidth())
                Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                    Button(onClick = { saved = draft; status = "Guardado" }, enabled = draft != saved) { Text("Guardar") }
                    TextButton(onClick = exit) { Text("Cerrar") }
                }
                Text(status)
                AppRowActions(onEdit = { status = "Editar" }, onDelete = { askDelete = true }) {
                    Row(Modifier.fillMaxWidth().padding(vertical = 12.dp)) {
                        Text("Registro de ejemplo", Modifier.weight(1f))
                        AppIconAction("lapiz", "Editar", { status = "Editar" })
                        AppIconAction("papelera", "Eliminar", { askDelete = true })
                    }
                }
                Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) { ModuleSwitch(true, {}, "Ejemplo activo"); ModuleChip("Seleccionado", true, {}) }
                TextButton(onClick = { finish() }) { Text("Terminar prueba") }
            }
            if (askDelete) AppConfirmation("¿Eliminar registro?", "Registro de ejemplo", "Eliminar", { status = "Eliminado"; askDelete = false }, { askDelete = false })
        } }
    }
}
