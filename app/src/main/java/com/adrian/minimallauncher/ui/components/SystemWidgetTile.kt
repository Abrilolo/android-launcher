package com.adrian.minimallauncher.ui.components

import android.content.Context
import android.graphics.drawable.BitmapDrawable
import android.os.Build
import android.util.SizeF
import android.view.View
import androidx.compose.foundation.Image
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.requiredSize
import androidx.compose.foundation.layout.size
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.unit.DpSize
import androidx.compose.ui.unit.dp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.core.graphics.drawable.toBitmap
import com.adrian.minimallauncher.SystemWidgets
import com.adrian.minimallauncher.data.GridSize
import com.adrian.minimallauncher.data.offeredProvider
import com.adrian.minimallauncher.ui.HomeData
import com.adrian.minimallauncher.ui.pageSizeOf
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

/** The size a widget has on the page, where it is only shown as a sample. Android feeds one live view per widget, so samples use its preview. */
val LocalWidgetSample = staticCompositionLocalOf<GridSize?> { null }

/** A widget of another app. While its app is hidden or blocked only a padlock shows, so it is not a way around the block. */
@Composable
fun SystemWidgetTile(widgetId: String, data: HomeData, modifier: Modifier) {
    val sampleSize = LocalWidgetSample.current
    if (offeredProvider(widgetId) != null || sampleSize != null) {
        SystemWidgetPicture(widgetId, sampleSize, modifier)
        return
    }
    val packageName = remember(widgetId) { SystemWidgets.info(widgetId)?.provider?.packageName }
    val label = remember(widgetId) { SystemWidgets.label(widgetId) }
    if (packageName != null && packageName in data.blockStates) {
        // Tapping says why a blocked one is closed; a hidden one has to be searched for, so it does not open from here.
        val blocked = data.blockStates[packageName]?.blocks == true
        Box(modifier.clickable(enabled = blocked, role = Role.Button) { data.onOpenApp(packageName) }, contentAlignment = Alignment.Center) {
            DotIcon(DotIcons.candado, done = false, contentDescription = "$label, bloqueado", size = 28.dp)
        }
        return
    }
    val context = LocalContext.current
    val view = remember(widgetId, context) { SystemWidgets.createView(context, widgetId) }
    if (view == null) {
        // Its app was uninstalled.
        Box(modifier, contentAlignment = Alignment.Center) { StrokeIcon("aviso", StrokeState.OFF, 28.dp) }
        return
    }
    BoxWithConstraints(modifier) {
        val w = maxWidth.value
        val h = maxHeight.value
        // The widget chooses its layout by the size it is told.
        LaunchedEffect(view, w, h) {
            runCatching {
                if (Build.VERSION.SDK_INT >= 31) view.updateAppWidgetSize(android.os.Bundle(), listOf(SizeF(w, h)))
                else @Suppress("DEPRECATION") view.updateAppWidgetSize(null, w.toInt(), h.toInt(), w.toInt(), h.toInt())
            }
        }
        key(view) { AndroidView({ view }, Modifier.fillMaxSize()) }
    }
}

/** The sample a widget brings, laid out at the size it will have on the page and shrunk to fit; or its picture, or its app's icon. */
@Composable
private fun SystemWidgetPicture(widgetId: String, size: GridSize?, modifier: Modifier) {
    val context = LocalContext.current
    val sample = remember(widgetId, context) { SystemWidgets.createSample(context, widgetId) }
    if (sample != null) {
        BoxWithConstraints(modifier, contentAlignment = Alignment.Center) {
            val real = size?.let { pageSizeOf(it) } ?: DpSize(maxWidth, maxHeight)
            val fit = minOf(maxWidth / real.width, maxHeight / real.height)
            key(sample) {
                AndroidView<View>({ sample }, Modifier.requiredSize(real).graphicsLayer { scaleX = fit; scaleY = fit })
            }
        }
        return
    }
    val picture by produceState<SamplePicture?>(null, widgetId) {
        value = withContext(Dispatchers.IO) { runCatching { loadPicture(context, widgetId) }.getOrNull() }
    }
    Box(modifier, contentAlignment = Alignment.Center) {
        picture?.let { Image(it.image, null, if (it.isIcon) Modifier.size(56.dp) else Modifier.fillMaxSize()) }
    }
}

private class SamplePicture(val image: ImageBitmap, val isIcon: Boolean)

private fun loadPicture(context: Context, widgetId: String): SamplePicture? {
    val info = SystemWidgets.info(widgetId) ?: return null
    val preview = info.loadPreviewImage(context, 0)
    val drawable = preview ?: context.packageManager.getApplicationIcon(info.provider.packageName)
    val w = drawable.intrinsicWidth.coerceAtLeast(1)
    val h = drawable.intrinsicHeight.coerceAtLeast(1)
    // Drawn shapes stay sharp at any size, so only photos keep their own.
    val scale = (800f / maxOf(w, h)).let { if (drawable is BitmapDrawable) it.coerceAtMost(1f) else it }
    val image = drawable.toBitmap((w * scale).toInt().coerceAtLeast(1), (h * scale).toInt().coerceAtLeast(1)).asImageBitmap()
    return SamplePicture(image, isIcon = preview == null)
}
