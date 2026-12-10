package com.example.deletedmsgsaver

import android.content.Context
import android.content.Intent
import android.net.Uri
import android.os.Bundle
import android.provider.Settings
import androidx.activity.ComponentActivity
import androidx.activity.SystemBarStyle
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.animation.animateContentSize
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.systemBars
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.darkColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.scale
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalLifecycleOwner
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.app.NotificationManagerCompat
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import kotlinx.coroutines.launch
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

// Palette: deep ink base, raised slate surfaces, one coral signal for deleted messages.
private val Ink = Color(0xFF0C0F18)
private val Slate = Color(0xFF151A28)
private val Raised = Color(0xFF1F2638)
private val TextHi = Color(0xFFECEEF6)
private val TextLo = Color(0xFF8D94AA)
private val Indigo = Color(0xFF6366F1)
private val Teal = Color(0xFF2DD4BF)
private val Signal = Color(0xFFFF6B6B)
private val Ok = Color(0xFF3DDC97)
private val Warn = Color(0xFFFFB84D)
private val Brand = Brush.linearGradient(listOf(Color(0xFF6366F1), Color(0xFF14B8A6)))

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge(
            statusBarStyle = SystemBarStyle.dark(android.graphics.Color.TRANSPARENT),
            navigationBarStyle = SystemBarStyle.dark(android.graphics.Color.TRANSPARENT)
        )
        setContent {
            MaterialTheme(
                colorScheme = darkColorScheme(
                    primary = Indigo,
                    background = Ink,
                    surface = Slate,
                    onSurface = TextHi,
                    onBackground = TextHi
                )
            ) { App() }
        }
    }
}

private fun listenerEnabled(ctx: Context): Boolean =
    NotificationManagerCompat.getEnabledListenerPackages(ctx).contains(ctx.packageName)

private fun openListenerSettings(ctx: Context) =
    ctx.startActivity(Intent(Settings.ACTION_NOTIFICATION_LISTENER_SETTINGS))

private fun openAppInfo(ctx: Context) = ctx.startActivity(
    Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS, Uri.parse("package:${ctx.packageName}"))
)

private fun openBatteryList(ctx: Context) =
    ctx.startActivity(Intent(Settings.ACTION_IGNORE_BATTERY_OPTIMIZATION_SETTINGS))

@Composable
fun App() {
    val ctx = LocalContext.current
    val dao = remember { Db.get(ctx).dao() }
    val scope = rememberCoroutineScope()
    var tab by remember { mutableIntStateOf(0) }
    var enabled by remember { mutableStateOf(listenerEnabled(ctx)) }
    var confirmClear by remember { mutableStateOf(false) }

    val lifecycle = LocalLifecycleOwner.current.lifecycle
    DisposableEffect(lifecycle) {
        val obs = LifecycleEventObserver { _, e ->
            if (e == Lifecycle.Event.ON_RESUME) enabled = listenerEnabled(ctx)
        }
        lifecycle.addObserver(obs)
        onDispose { lifecycle.removeObserver(obs) }
    }

    val deleted by remember { dao.deleted() }.collectAsState(initial = emptyList<Msg>())
    val saved by remember { dao.all() }.collectAsState(initial = emptyList<Msg>())
    val shown = if (tab == 0) deleted else saved

    Column(
        Modifier
            .fillMaxSize()
            .background(Ink)
            .windowInsetsPadding(WindowInsets.systemBars)
    ) {
        Header(enabled) { openListenerSettings(ctx) }
        Segmented(tab, deleted.size) { tab = it }
        LazyColumn(
            Modifier.weight(1f),
            contentPadding = PaddingValues(20.dp, 16.dp, 20.dp, 28.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            if (!enabled) item { EnableCard(ctx) }
            if (shown.isEmpty()) item { EmptyState(tab) }
            items(shown, key = { it.id }) { MsgCard(it) }
            item { SetupCard(ctx) }
            item {
                TextButton(onClick = { confirmClear = true }) {
                    Text("Clear all saved messages", color = TextLo, fontSize = 14.sp)
                }
            }
        }
    }

    if (confirmClear) {
        AlertDialog(
            onDismissRequest = { confirmClear = false },
            containerColor = Raised,
            title = { Text("Clear all saved messages?", color = TextHi) },
            text = {
                Text(
                    "This permanently deletes every message Recall has saved on this phone.",
                    color = TextLo
                )
            },
            confirmButton = {
                TextButton(onClick = {
                    scope.launch { dao.clear() }
                    confirmClear = false
                }) { Text("Clear all", color = Signal) }
            },
            dismissButton = {
                TextButton(onClick = { confirmClear = false }) { Text("Cancel", color = TextHi) }
            }
        )
    }
}

@Composable
private fun Header(enabled: Boolean, onFix: () -> Unit) {
    Row(
        Modifier
            .fillMaxWidth()
            .padding(horizontal = 20.dp, vertical = 18.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Box(
            Modifier
                .size(46.dp)
                .clip(RoundedCornerShape(15.dp))
                .background(Brand)
        ) {
            Image(
                painterResource(R.drawable.ic_launcher_foreground),
                contentDescription = null,
                modifier = Modifier
                    .fillMaxSize()
                    .scale(1.75f)
            )
        }
        Spacer(Modifier.width(14.dp))
        Column(Modifier.weight(1f)) {
            Text(
                "Recall",
                color = TextHi,
                fontSize = 28.sp,
                fontWeight = FontWeight.Bold,
                letterSpacing = (-0.6).sp
            )
            Row(
                verticalAlignment = Alignment.CenterVertically,
                modifier = Modifier.clickable(enabled = !enabled, onClick = onFix)
            ) {
                Box(
                    Modifier
                        .size(8.dp)
                        .clip(CircleShape)
                        .background(if (enabled) Ok else Warn)
                )
                Spacer(Modifier.width(7.dp))
                Text(
                    if (enabled) "Listening to WhatsApp" else "Not listening. Tap to turn on access",
                    color = TextLo,
                    fontSize = 13.sp
                )
            }
        }
    }
}

@Composable
private fun Segmented(tab: Int, deletedCount: Int, onTab: (Int) -> Unit) {
    val labels = listOf(
        if (deletedCount > 0) "Deleted ($deletedCount)" else "Deleted",
        "All saved"
    )
    Row(
        Modifier
            .padding(horizontal = 20.dp)
            .fillMaxWidth()
            .clip(RoundedCornerShape(16.dp))
            .background(Slate)
            .padding(4.dp)
    ) {
        labels.forEachIndexed { i, label ->
            val sel = tab == i
            Box(
                Modifier
                    .weight(1f)
                    .clip(RoundedCornerShape(12.dp))
                    .background(if (sel) Raised else Color.Transparent)
                    .clickable { onTab(i) }
                    .padding(vertical = 11.dp),
                contentAlignment = Alignment.Center
            ) {
                Text(
                    label,
                    color = if (sel) TextHi else TextLo,
                    fontSize = 14.sp,
                    fontWeight = if (sel) FontWeight.SemiBold else FontWeight.Normal
                )
            }
        }
    }
}

@Composable
private fun MsgCard(m: Msg) {
    val shape = RoundedCornerShape(20.dp)
    Row(
        Modifier
            .fillMaxWidth()
            .clip(shape)
            .background(if (m.deleted) Signal.copy(alpha = 0.09f) else Slate)
            .padding(14.dp)
    ) {
        Avatar(m.sender)
        Spacer(Modifier.width(12.dp))
        Column(Modifier.weight(1f)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(
                    m.sender,
                    color = TextHi,
                    fontWeight = FontWeight.SemiBold,
                    fontSize = 15.sp,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.weight(1f, fill = false)
                )
                if (m.chat != m.sender) {
                    Text(
                        "  in ${m.chat}",
                        color = TextLo,
                        fontSize = 12.sp,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            }
            Spacer(Modifier.height(4.dp))
            Text(m.text, color = TextHi.copy(alpha = 0.94f), fontSize = 15.sp, lineHeight = 21.sp)
            Spacer(Modifier.height(8.dp))
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(
                    SimpleDateFormat("EEE d MMM, HH:mm", Locale.getDefault()).format(Date(m.time)),
                    color = TextLo,
                    fontSize = 12.sp
                )
                if (m.deleted) {
                    Spacer(Modifier.width(8.dp))
                    Text(
                        "Deleted",
                        color = Signal,
                        fontSize = 12.sp,
                        fontWeight = FontWeight.SemiBold,
                        modifier = Modifier
                            .clip(RoundedCornerShape(50))
                            .background(Signal.copy(alpha = 0.16f))
                            .padding(horizontal = 9.dp, vertical = 3.dp)
                    )
                }
            }
        }
    }
}

@Composable
private fun Avatar(name: String) {
    val colors = listOf(
        Color(0xFF6366F1), Color(0xFF2DD4BF), Color(0xFFE5739B),
        Color(0xFFF2A33A), Color(0xFF4DA3FF), Color(0xFF9B6BFF)
    )
    val c = colors[(name.hashCode() and 0x7fffffff) % colors.size]
    Box(
        Modifier
            .size(42.dp)
            .clip(CircleShape)
            .background(c.copy(alpha = 0.2f)),
        contentAlignment = Alignment.Center
    ) {
        Text(
            name.trim().take(1).uppercase().ifEmpty { "?" },
            color = c,
            fontWeight = FontWeight.Bold,
            fontSize = 17.sp
        )
    }
}

@Composable
private fun EmptyState(tab: Int) {
    Column(
        Modifier
            .fillMaxWidth()
            .padding(horizontal = 12.dp, vertical = 36.dp),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        Text(
            if (tab == 0) "No deleted messages yet" else "Nothing saved yet",
            color = TextHi,
            fontSize = 18.sp,
            fontWeight = FontWeight.SemiBold
        )
        Spacer(Modifier.height(6.dp))
        Text(
            if (tab == 0) "When someone deletes a message you were notified about, it shows up here."
            else "New WhatsApp messages are saved as they arrive, as long as you get a notification.",
            color = TextLo,
            fontSize = 14.sp,
            lineHeight = 20.sp
        )
    }
}

@Composable
private fun EnableCard(ctx: Context) {
    Column(
        Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(20.dp))
            .background(Slate)
            .padding(18.dp)
    ) {
        Text("Notification access is off", color = TextHi, fontSize = 16.sp, fontWeight = FontWeight.SemiBold)
        Spacer(Modifier.height(4.dp))
        Text(
            "Recall can't see WhatsApp messages until you turn it on.",
            color = TextLo,
            fontSize = 14.sp
        )
        Spacer(Modifier.height(14.dp))
        PillButton("Turn on notification access", true) { openListenerSettings(ctx) }
    }
}

@Composable
private fun SetupCard(ctx: Context) {
    var open by remember { mutableStateOf(false) }
    Column(
        Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(20.dp))
            .background(Slate)
            .animateContentSize()
    ) {
        Row(
            Modifier
                .fillMaxWidth()
                .clickable { open = !open }
                .padding(16.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Column(Modifier.weight(1f)) {
                Text(
                    "Keep Recall running on Samsung",
                    color = TextHi,
                    fontWeight = FontWeight.SemiBold,
                    fontSize = 15.sp
                )
                Text(
                    "One UI can stop background apps. Do this once.",
                    color = TextLo,
                    fontSize = 13.sp
                )
            }
            Text(if (open) "Hide" else "Show", color = Teal, fontSize = 14.sp, fontWeight = FontWeight.SemiBold)
        }
        if (open) {
            Column(
                Modifier.padding(start = 16.dp, end = 16.dp, bottom = 16.dp),
                verticalArrangement = Arrangement.spacedBy(14.dp)
            ) {
                Step(1, "Allow restricted settings", "If notification access is greyed out, open App info, tap the three dots at the top right and choose Allow restricted settings.")
                Step(2, "Set battery to Unrestricted", "In App info, open Battery and choose Unrestricted.")
                Step(3, "Stop Samsung putting it to sleep", "Go to Settings, Battery, Background usage limits. Turn off Put unused apps to sleep and remove Recall from the sleeping lists.")
                Step(4, "Pin it in recents", "In the recent apps screen, tap the Recall icon and choose Keep open.")
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    PillButton("Open app info", true) { openAppInfo(ctx) }
                    PillButton("Battery list", false) { openBatteryList(ctx) }
                }
            }
        }
    }
}

@Composable
private fun Step(n: Int, title: String, body: String) {
    Row {
        Box(
            Modifier
                .size(24.dp)
                .clip(CircleShape)
                .background(Raised),
            contentAlignment = Alignment.Center
        ) { Text("$n", color = TextHi, fontSize = 12.sp, fontWeight = FontWeight.SemiBold) }
        Spacer(Modifier.width(12.dp))
        Column(Modifier.weight(1f)) {
            Text(title, color = TextHi, fontSize = 14.sp, fontWeight = FontWeight.SemiBold)
            Spacer(Modifier.height(2.dp))
            Text(body, color = TextLo, fontSize = 13.sp, lineHeight = 19.sp)
        }
    }
}

@Composable
private fun PillButton(label: String, filled: Boolean, onClick: () -> Unit) {
    Box(
        Modifier
            .clip(RoundedCornerShape(50))
            .then(if (filled) Modifier.background(Brand) else Modifier.background(Raised))
            .clickable(onClick = onClick)
            .padding(horizontal = 18.dp, vertical = 11.dp),
        contentAlignment = Alignment.Center
    ) {
        Text(
            label,
            color = Color.White,
            fontSize = 14.sp,
            fontWeight = FontWeight.SemiBold
        )
    }
}
