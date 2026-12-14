package com.mr.floty

import android.content.ActivityNotFoundException
import android.content.Context
import android.content.Intent
import android.net.Uri
import android.webkit.ValueCallback

internal object FileChooserBridge {
    private const val EXTRA_CHOOSER_INTENT = "com.mr.floty.extra.CHOOSER_INTENT"
    private var pendingCallback: ValueCallback<Array<Uri>>? = null

    fun open(
        context: Context,
        callback: ValueCallback<Array<Uri>>,
        chooserIntent: Intent
    ): Boolean {
        complete(null)
        pendingCallback = callback

        return try {
            context.startActivity(
                Intent(context, FileChooserActivity::class.java).apply {
                    addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                    putExtra(EXTRA_CHOOSER_INTENT, chooserIntent)
                }
            )
            true
        } catch (_: ActivityNotFoundException) {
            complete(null)
            false
        }
    }

    fun complete(result: Array<Uri>?) {
        val callback = pendingCallback
        pendingCallback = null
        callback?.onReceiveValue(result)
    }

    @Suppress("DEPRECATION")
    fun chooserIntent(intent: Intent): Intent? =
        if (android.os.Build.VERSION.SDK_INT >= android.os.Build.VERSION_CODES.TIRAMISU) {
            intent.getParcelableExtra(EXTRA_CHOOSER_INTENT, Intent::class.java)
        } else {
            intent.getParcelableExtra<Intent>(EXTRA_CHOOSER_INTENT)
        }
}
