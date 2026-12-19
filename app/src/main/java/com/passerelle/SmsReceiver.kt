package com.passerelle

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.provider.Telephony
import org.json.JSONObject

class SmsReceiver : BroadcastReceiver() {
    override fun onReceive(ctx: Context, i: Intent) {
        if (i.action != Telephony.Sms.Intents.SMS_RECEIVED_ACTION) return
        val msgs = Telephony.Sms.Intents.getMessagesFromIntent(i)
        val sender = msgs.firstOrNull()?.originatingAddress ?: return
        val body = msgs.joinToString("") { it.messageBody ?: "" }
        val p = ctx.getSharedPreferences("cfg", Context.MODE_PRIVATE)
        val url = p.getString("url", "") ?: return
        val key = p.getString("key", "") ?: return
        if (url.isBlank()) return
        val pending = goAsync()
        Thread {
            try {
                Api.request(
                    url, "/api/gateway/sms", key, "POST",
                    JSONObject().put("sender", sender).put("body", body).put("at", System.currentTimeMillis())
                )
            } finally {
                pending.finish()
            }
        }.start()
    }
}
