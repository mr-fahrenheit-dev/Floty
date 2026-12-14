package com.mr.floty

import android.content.ActivityNotFoundException
import android.content.Context
import android.content.Intent
import android.net.Uri
import android.util.Log
import android.webkit.ValueCallback
import android.webkit.WebChromeClient

internal object FileChooserBridge {
    private const val EXTRA_CHOOSER_INTENT = "com.mr.floty.extra.CHOOSER_INTENT"
    private var pendingCallback: ValueCallback<Array<Uri>>? = null
    private val persistedUris = mutableSetOf<Uri>()

    fun createChooserIntent(params: WebChromeClient.FileChooserParams): Intent =
        params.createIntent().apply {
            if (!params.isCaptureEnabled) {
                action = Intent.ACTION_OPEN_DOCUMENT
                addCategory(Intent.CATEGORY_OPENABLE)
                addFlags(
                    Intent.FLAG_GRANT_READ_URI_PERMISSION or
                        Intent.FLAG_GRANT_PERSISTABLE_URI_PERMISSION
                )
            }
        }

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

    fun trackPersistedUri(uri: Uri) {
        persistedUris.add(uri)
    }

    fun releasePersistedPermissions(context: Context) {
        persistedUris.forEach { uri ->
            try {
                context.contentResolver.releasePersistableUriPermission(
                    uri,
                    Intent.FLAG_GRANT_READ_URI_PERMISSION
                )
            } catch (exception: SecurityException) {
                Log.w("FlotyFileChooser", "Unable to release persisted file access", exception)
            }
        }
        persistedUris.clear()
    }

    @Suppress("DEPRECATION")
    fun chooserIntent(intent: Intent): Intent? =
        if (android.os.Build.VERSION.SDK_INT >= android.os.Build.VERSION_CODES.TIRAMISU) {
            intent.getParcelableExtra(EXTRA_CHOOSER_INTENT, Intent::class.java)
        } else {
            intent.getParcelableExtra<Intent>(EXTRA_CHOOSER_INTENT)
        }
}
