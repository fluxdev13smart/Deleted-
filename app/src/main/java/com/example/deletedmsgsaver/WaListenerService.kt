package com.example.deletedmsgsaver

import android.app.Notification
import android.content.ComponentName
import android.service.notification.NotificationListenerService
import android.service.notification.StatusBarNotification
import androidx.core.app.NotificationCompat
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.launch

class WaListenerService : NotificationListenerService() {

    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)

    override fun onListenerConnected() {
        super.onListenerConnected()
    }

    // Samsung's battery manager sometimes drops listeners; ask the system to bind us again.
    override fun onListenerDisconnected() {
        super.onListenerDisconnected()
        runCatching { requestRebind(ComponentName(this, WaListenerService::class.java)) }
    }

    override fun onNotificationPosted(sbn: StatusBarNotification) {
        if (sbn.packageName !in WA_PACKAGES) return
        val n = sbn.notification
        if (n.flags and Notification.FLAG_GROUP_SUMMARY != 0) return

        val extras = n.extras
        val title = extras.getCharSequence(Notification.EXTRA_TITLE)?.toString().orEmpty()
        val parsed = mutableListOf<Triple<String, String, Pair<String, Long>>>() // chat, sender, (text, time)

        val style = NotificationCompat.MessagingStyle.extractMessagingStyleFromNotification(n)
        if (style != null && style.messages.isNotEmpty()) {
            val me = style.user.name?.toString()
            val convo = style.conversationTitle?.toString()
            for (m in style.messages) {
                val sender = m.person?.name?.toString() ?: title
                if (sender.isBlank() || sender == me) continue
                val chat = convo ?: sender
                parsed += Triple(chat, sender, m.text.toString() to m.timestamp)
            }
        } else {
            val text = extras.getCharSequence(Notification.EXTRA_TEXT)?.toString().orEmpty()
            if (title.isNotBlank() && text.isNotBlank()) {
                parsed += Triple(title, title, text to n.`when`)
            }
        }
        if (parsed.isEmpty()) return

        val dao = Db.get(this).dao()
        scope.launch {
            for ((chat, sender, tt) in parsed) {
                val (text, time) = tt
                if (isDeletedMarker(text)) {
                    val updated = dao.markDeleted(chat, sender, time)
                    if (updated == 0) dao.markLatestDeleted(sender)
                } else if (!isNoise(text)) {
                    dao.insert(Msg(chat = chat, sender = sender, text = text, time = time))
                }
            }
        }
    }

    private fun isDeletedMarker(t: String): Boolean =
        t.contains("this message was deleted", ignoreCase = true)

    // Skip summary lines like "3 new messages" or "Checking for new messages".
    private fun isNoise(t: String): Boolean =
        Regex("^\\d+ new messages?$", RegexOption.IGNORE_CASE).matches(t.trim()) ||
            t.equals("Checking for new messages", ignoreCase = true)

    companion object {
        val WA_PACKAGES = setOf("com.whatsapp", "com.whatsapp.w4b")
    }
}
