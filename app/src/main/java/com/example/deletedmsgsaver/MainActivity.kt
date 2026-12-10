package com.example.deletedmsgsaver

import android.content.Context
import android.content.Intent
import android.net.Uri
import android.os.Bundle
import android.provider.Settings
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Tab
import androidx.compose.material3.TabRow
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalLifecycleOwner
import androidx.compose.ui.unit.dp
import androidx.core.app.NotificationManagerCompat
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import kotlinx.coroutines.launch
import java.text.DateFormat
import java.util.Date

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContent { MaterialTheme { App() } }
    }
}

private fun listenerEnabled(ctx: Context): Boolean =
    NotificationManagerCompat.getEnabledListenerPackages(ctx).contains(ctx.packageName)

@Composable
fun App() {
    val ctx = LocalContext.current
    val dao = remember { Db.get(ctx).dao() }
    val scope = rememberCoroutineScope()
    var tab by remember { mutableIntStateOf(0) }
    var enabled by remember { mutableStateOf(listenerEnabled(ctx)) }
    var showHelp by remember { mutableStateOf(false) }

    val lifecycle = LocalLifecycleOwner.current.lifecycle
    DisposableEffect(lifecycle) {
        val obs = LifecycleEventObserver { _, e ->
            if (e == Lifecycle.Event.ON_RESUME) enabled = listenerEnabled(ctx)
        }
        lifecycle.addObserver(obs)
        onDispose { lifecycle.removeObserver(obs) }
    }

    val flow = remember(tab) { if (tab == 0) dao.deleted() else dao.all() }
    val items by flow.collectAsState(initial = emptyList())

    Column(Modifier.fillMaxSize().padding(top = 32.dp)) {
        Text(
            "Deleted Msg Saver",
            style = MaterialTheme.typography.headlineSmall,
            modifier = Modifier.padding(16.dp)
        )

        if (!enabled) {
            Card(Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 8.dp)) {
                Column(Modifier.padding(16.dp)) {
                    Text("Notification access is off", style = MaterialTheme.typography.titleMedium)
                    Text("The app needs it to read WhatsApp notifications and save the messages.")
                    Button(
                        onClick = { ctx.startActivity(Intent(Settings.ACTION_NOTIFICATION_LISTENER_SETTINGS)) },
                        modifier = Modifier.padding(top = 8.dp)
                    ) { Text("Grant notification access") }
                }
            }
        }

        TextButton(onClick = { showHelp = !showHelp }, modifier = Modifier.padding(horizontal = 8.dp)) {
            Text(if (showHelp) "Hide Samsung setup" else "Samsung setup (keep it running)")
        }
        if (showHelp) SamsungHelp(ctx)

        TabRow(selectedTabIndex = tab) {
            Tab(selected = tab == 0, onClick = { tab = 0 }, text = { Text("Deleted") })
            Tab(selected = tab == 1, onClick = { tab = 1 }, text = { Text("All saved") })
        }

        if (items.isEmpty()) {
            Text(
                if (tab == 0) "No deleted messages yet. They show up here after someone deletes one you were notified about."
                else "Nothing saved yet.",
                modifier = Modifier.padding(16.dp)
            )
        }

        LazyColumn(
            Modifier.weight(1f),
            verticalArrangement = Arrangement.spacedBy(8.dp),
            contentPadding = androidx.compose.foundation.layout.PaddingValues(16.dp)
        ) {
            items(items, key = { it.id }) { m -> MsgRow(m) }
        }

        TextButton(
            onClick = { scope.launch { dao.clear() } },
            modifier = Modifier.padding(horizontal = 8.dp)
        ) { Text("Clear all saved messages") }
    }
}

@Composable
private fun MsgRow(m: Msg) {
    Card(Modifier.fillMaxWidth()) {
        Column(Modifier.padding(12.dp)) {
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                Text(
                    if (m.chat == m.sender) m.sender else "${m.sender} · ${m.chat}",
                    style = MaterialTheme.typography.titleSmall
                )
                if (m.deleted) Text("DELETED", color = Color(0xFFC62828), style = MaterialTheme.typography.labelMedium)
            }
            Text(m.text, modifier = Modifier.padding(vertical = 4.dp))
            Text(
                DateFormat.getDateTimeInstance(DateFormat.MEDIUM, DateFormat.SHORT).format(Date(m.time)),
                style = MaterialTheme.typography.labelSmall
            )
        }
    }
}

@Composable
private fun SamsungHelp(ctx: Context) {
    Card(Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 8.dp)) {
        Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
            Text("Do these once so One UI doesn't kill the app:", style = MaterialTheme.typography.titleSmall)
            Text("1. Battery → set this app to Unrestricted.")
            Text("2. Settings → Battery → Background usage limits: turn off \"Put unused apps to sleep\" and remove this app from Sleeping / Deep sleeping apps.")
            Text("3. In the recent apps screen, tap this app's icon and choose \"Keep open\".")
            Text("4. Keep WhatsApp notifications on and don't mute chats you want saved.")
            OutlinedButton(onClick = {
                ctx.startActivity(Intent(Settings.ACTION_IGNORE_BATTERY_OPTIMIZATION_SETTINGS))
            }) { Text("Open battery optimization list") }
            OutlinedButton(onClick = {
                ctx.startActivity(
                    Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS, Uri.parse("package:${ctx.packageName}"))
                )
            }) { Text("Open app info (Battery → Unrestricted)") }
        }
    }
}
