package com.passerelle

import android.Manifest
import android.app.Activity
import android.content.Intent
import android.os.Bundle
import android.widget.Button
import android.widget.EditText
import android.widget.LinearLayout
import android.widget.TextView

class MainActivity : Activity() {
    override fun onCreate(b: Bundle?) {
        super.onCreate(b)
        val p = getSharedPreferences("cfg", MODE_PRIVATE)
        val pad = 32
        val root = LinearLayout(this).apply { orientation = LinearLayout.VERTICAL; setPadding(pad, pad, pad, pad) }

        fun field(hint: String, pref: String): EditText = EditText(this).apply {
            this.hint = hint
            setText(p.getString(pref, ""))
            root.addView(this)
        }

        root.addView(TextView(this).apply { text = "Passerelle paiement"; textSize = 20f })
        val url = field("URL du backend (https://...)", "url")
        val key = field("Cle passerelle (GATEWAY_KEY)", "key")
        val tpl = field("Code USSD: *811*2*2*{phone}*{phone}*{amount}*TONCODE#", "template")

        root.addView(Button(this).apply {
            text = "Enregistrer et demarrer"
            setOnClickListener {
                p.edit()
                    .putString("url", url.text.toString().trim())
                    .putString("key", key.text.toString().trim())
                    .putString("template", tpl.text.toString().trim())
                    .apply()
                requestPermissions(
                    arrayOf(
                        Manifest.permission.CALL_PHONE, Manifest.permission.READ_PHONE_STATE,
                        Manifest.permission.RECEIVE_SMS, Manifest.permission.READ_SMS,
                        Manifest.permission.POST_NOTIFICATIONS
                    ), 1
                )
                startForegroundService(Intent(this@MainActivity, GatewayService::class.java))
            }
        })
        root.addView(Button(this).apply {
            text = "Arreter"
            setOnClickListener { stopService(Intent(this@MainActivity, GatewayService::class.java)) }
        })
        root.addView(TextView(this).apply {
            text = "Astuce : desactivez l'optimisation de batterie pour cette app et gardez le telephone branche."
        })
        setContentView(root)
    }
}
