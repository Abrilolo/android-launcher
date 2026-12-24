package com.adrian.minimallauncher.data

/**
 * A user-editable app category in the swipe-up App Drawer (e.g. Trabajo, Redes, Juegos).
 * When [isDistraction] is true, its apps are hidden during the schedules unless they have a block of their own.
 * When [visible] is true, the category is shown in the App Drawer.
 */
data class AppCategory(
    val id: String,
    val name: String,
    /** Name of its stroke icon. */
    val icon: String = NEW_GROUP_ICON,
    val isDistraction: Boolean = false,
    val visible: Boolean = true,
)

const val NEW_GROUP_ICON = "etiqueta"

data class LauncherApp(
    val packageName: String,
    val label: String,
    /** The group it belongs to, or [ALL_APPS] when it has none. */
    val categoryId: String,
    /** A bank app: only inside Bancos, behind the fingerprint. */
    val isVault: Boolean = false,
    /** Listed on the home screen, whatever its group is. */
    val onHome: Boolean = false,
    val block: BlockType = BlockType.NONE,
)
