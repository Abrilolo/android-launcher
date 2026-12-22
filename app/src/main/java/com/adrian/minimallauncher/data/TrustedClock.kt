package com.adrian.minimallauncher.data

import android.os.Build
import android.os.SystemClock
import java.time.Instant
import java.time.LocalDateTime
import java.time.ZoneId

/** The time from the network when the phone has it, so moving the phone's date does not lift a block. */
object TrustedClock {
    fun millis(): Long =
        if (Build.VERSION.SDK_INT >= 33) runCatching { SystemClock.currentNetworkTimeClock().millis() }.getOrElse { System.currentTimeMillis() }
        else System.currentTimeMillis()

    fun now(): LocalDateTime = LocalDateTime.ofInstant(Instant.ofEpochMilli(millis()), ZoneId.systemDefault())
}
