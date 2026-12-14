package com.mr.floty

import android.app.Activity
import android.content.ActivityNotFoundException
import android.content.Intent
import android.os.Bundle
import android.webkit.WebChromeClient
import android.widget.Toast

class FileChooserActivity : Activity() {
    @Suppress("DEPRECATION")
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        if (savedInstanceState != null) return

        val chooserIntent = FileChooserBridge.chooserIntent(intent)
        if (chooserIntent == null) {
            FileChooserBridge.complete(null)
            finish()
            return
        }

        try {
            startActivityForResult(chooserIntent, REQUEST_CODE)
        } catch (_: ActivityNotFoundException) {
            Toast.makeText(this, "No hay una aplicación para elegir archivos", Toast.LENGTH_SHORT).show()
            FileChooserBridge.complete(null)
            finish()
        }
    }

    @Deprecated("Deprecated in Android")
    override fun onActivityResult(requestCode: Int, resultCode: Int, data: Intent?) {
        super.onActivityResult(requestCode, resultCode, data)
        if (requestCode == REQUEST_CODE) {
            FileChooserBridge.complete(
                WebChromeClient.FileChooserParams.parseResult(resultCode, data)
            )
            finish()
        }
    }

    private companion object {
        const val REQUEST_CODE = 1001
    }
}
