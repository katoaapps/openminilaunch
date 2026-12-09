package com.katoaapps.openminilaunch.ui.launcher.home

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.platform.LocalContext
import androidx.core.content.ContextCompat
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.repeatOnLifecycle
import kotlinx.coroutines.delay
import java.time.LocalDateTime
import java.time.format.DateTimeFormatter
import java.util.Locale

internal data class HomeDateTimeParts(
    val date: String,
    val time: String,
)

@Composable
internal fun rememberHomeDateTimeParts(
    datePattern: String,
    showDate: Boolean,
    showClock: Boolean,
    use24HourClock: Boolean,
): HomeDateTimeParts {
    val context = LocalContext.current
    val lifecycleOwner = LocalLifecycleOwner.current
    var currentDateTime by remember { mutableStateOf(LocalDateTime.now()) }

    LaunchedEffect(lifecycleOwner) {
        lifecycleOwner.lifecycle.repeatOnLifecycle(Lifecycle.State.STARTED) {
            while (true) {
                // Refresh immediately after every foreground transition, then stay aligned to the
                // next real minute instead of resuming from a stale suspended delay.
                currentDateTime = LocalDateTime.now()
                delay(millisUntilNextMinute())
            }
        }
    }
    DisposableEffect(context) {
        val receiver = object : BroadcastReceiver() {
            override fun onReceive(context: Context?, intent: Intent?) {
                currentDateTime = LocalDateTime.now()
            }
        }
        val filter = IntentFilter().apply {
            addAction(Intent.ACTION_DATE_CHANGED)
            addAction(Intent.ACTION_TIME_CHANGED)
            addAction(Intent.ACTION_TIMEZONE_CHANGED)
            addAction(Intent.ACTION_LOCALE_CHANGED)
        }
        ContextCompat.registerReceiver(
            context,
            receiver,
            filter,
            ContextCompat.RECEIVER_EXPORTED,
        )
        onDispose { runCatching { context.unregisterReceiver(receiver) } }
    }
    return formatHomeDateTimeParts(
        dateTime = currentDateTime,
        datePattern = datePattern,
        showDate = showDate,
        showClock = showClock,
        use24HourClock = use24HourClock,
    )
}

internal fun formatHomeDateTimeParts(
    dateTime: LocalDateTime,
    datePattern: String,
    showDate: Boolean,
    showClock: Boolean,
    use24HourClock: Boolean,
    locale: Locale = Locale.getDefault(),
): HomeDateTimeParts {
    val date = if (showDate) {
        dateTime.format(DateTimeFormatter.ofPattern(datePattern, locale)).uppercase(locale)
    } else {
        ""
    }
    val time = if (showClock) {
        val timePattern = if (use24HourClock) "HH:mm" else "h:mm a"
        dateTime.format(DateTimeFormatter.ofPattern(timePattern, locale))
    } else {
        ""
    }
    return HomeDateTimeParts(date = date, time = time)
}

internal fun millisUntilNextMinute(nowMillis: Long = System.currentTimeMillis()): Long {
    return 60_000L - (nowMillis % 60_000L)
}
