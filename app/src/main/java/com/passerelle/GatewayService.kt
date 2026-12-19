package com.passerelle

import android.Manifest
import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.Service
import android.content.Intent
import android.content.pm.PackageManager
import android.os.Handler
import android.os.IBinder
import android.os.Looper
import android.telephony.TelephonyManager
import org.json.JSONObject
import java.util.concurrent.CountDownLatch
import java.util.concurrent.TimeUnit

class GatewayService : Service() {
    @Volatile private var running = false

    override fun onBind(i: Intent?): IBinder? = null

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        val nm = getSystemService(NotificationManager::class.java)
        nm.createNotificationChannel(NotificationChannel("gw", "Passerelle", NotificationManager.IMPORTANCE_LOW))
        val n = Notification.Builder(this, "gw")
            .setContentTitle("Passerelle de paiement active")
            .setSmallIcon(android.R.drawable.stat_notify_sync)
            .build()
        startForeground(1, n)
        if (!running) {
            running = true
            Thread { loop() }.start()
        }
        return START_STICKY
    }

    override fun onDestroy() {
        running = false
        super.onDestroy()
    }

    private fun loop() {
        val p = getSharedPreferences("cfg", MODE_PRIVATE)
        while (running) {
            val base = p.getString("url", "") ?: ""
            val key = p.getString("key", "") ?: ""
            val template = p.getString("template", "") ?: ""
            var busy = false
            try {
                if (base.isNotBlank() && template.isNotBlank()) { // code USSD vide = mode SMS seulement (aucun appel serveur)
                    val job = Api.request(base, "/api/gateway/jobs", key)?.optJSONObject("job")
                    if (job != null) { runUssd(job, base, key, template); busy = true }
                }
            } catch (e: Exception) {
            }
            Thread.sleep(if (busy) 1500 else 8000) // 8 s au repos : économise les appels Vercel/Appwrite
        }
    }

    private fun runUssd(job: JSONObject, base: String, key: String, template: String) {
        // Remplace {phone} et {amount} dans le code USSD que VOUS avez saisi dans l'app
        val code = template
            .replace("{phone}", job.getString("phone"))
            .replace("{amount}", job.getInt("amount").toString())
        var ok = false
        var text = ""
        if (template.isBlank()) {
            text = "Code USSD non configure"
        } else if (checkSelfPermission(Manifest.permission.CALL_PHONE) != PackageManager.PERMISSION_GRANTED) {
            text = "Permission CALL_PHONE manquante"
        } else {
            val tm = getSystemService(TELEPHONY_SERVICE) as TelephonyManager
            val latch = CountDownLatch(1)
            tm.sendUssdRequest(code, object : TelephonyManager.UssdResponseCallback() {
                override fun onReceiveUssdResponse(t: TelephonyManager, r: String, resp: CharSequence) {
                    ok = true; text = resp.toString(); latch.countDown()
                }

                override fun onReceiveUssdResponseFailed(t: TelephonyManager, r: String, failureCode: Int) {
                    text = "Echec USSD code $failureCode"; latch.countDown()
                }
            }, Handler(Looper.getMainLooper()))
            if (!latch.await(30, TimeUnit.SECONDS)) text = "Timeout USSD"
        }
        Api.request(
            base, "/api/gateway/ussd-result", key, "POST",
            JSONObject().put("orderId", job.getString("id")).put("ok", ok).put("text", text)
        )
    }
}
