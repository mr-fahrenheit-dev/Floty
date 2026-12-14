package com.mr.floty

import android.app.Activity
import android.content.ActivityNotFoundException
import android.content.Intent
import android.net.Uri
import android.os.Bundle
import android.util.Log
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
            val files = WebChromeClient.FileChooserParams.parseResult(resultCode, data)
            if (files != null && data != null && !persistReadPermission(data, files)) {
                Toast.makeText(this, "No se pudo conservar el acceso al archivo", Toast.LENGTH_LONG).show()
                FileChooserBridge.complete(null)
                finish()
                return
            }
            FileChooserBridge.complete(files)
            finish()
        }
    }

    private fun persistReadPermission(data: Intent, files: Array<Uri>): Boolean {
        val resultFlags = data.flags
        if (
            (resultFlags and Intent.FLAG_GRANT_PERSISTABLE_URI_PERMISSION) == 0 ||
            (resultFlags and Intent.FLAG_GRANT_READ_URI_PERMISSION) == 0
        ) {
            Log.e(TAG, "File provider did not grant persistent read access")
            return false
        }

        return try {
            files.forEach { uri ->
                contentResolver.takePersistableUriPermission(
                    uri,
                    Intent.FLAG_GRANT_READ_URI_PERMISSION
                )
                FileChooserBridge.trackPersistedUri(uri)
            }
            true
        } catch (exception: SecurityException) {
            Log.e(TAG, "Unable to keep read access to selected file", exception)
            false
        }
    }

    private companion object {
        const val TAG = "FlotyFileChooser"
        const val REQUEST_CODE = 1001
    }
}
