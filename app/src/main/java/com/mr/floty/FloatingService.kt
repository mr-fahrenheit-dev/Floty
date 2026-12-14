package com.mr.floty

import android.annotation.SuppressLint
import android.content.Intent
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.Service
import android.graphics.Color
import android.graphics.PixelFormat
import android.graphics.drawable.GradientDrawable
import android.net.Uri
import android.os.Build
import android.os.IBinder
import android.view.Gravity
import android.view.MotionEvent
import android.view.View
import android.view.WindowManager
import android.view.inputmethod.EditorInfo
import android.webkit.CookieManager
import android.webkit.WebChromeClient
import android.webkit.WebView
import android.webkit.WebViewClient
import android.webkit.ValueCallback
import android.widget.Button
import android.widget.EditText
import android.widget.ImageView
import android.widget.LinearLayout
import android.widget.TextView
import android.widget.Toast
import androidx.core.app.NotificationCompat

class FloatingService : Service() {

    private lateinit var windowManager: WindowManager
    private lateinit var rootLayout: LinearLayout
    private lateinit var contentLayout: LinearLayout
    private lateinit var bubbleBtn: ImageView
    private lateinit var webView: WebView
    private lateinit var urlInput: EditText
    private lateinit var params: WindowManager.LayoutParams
    private var isMinimized = false
    private var savedWidth = 750
    private var savedHeight = 1050

    override fun onBind(intent: Intent?): IBinder? = null

    @SuppressLint("SetJavaScriptEnabled", "ClickableViewAccessibility")
    override fun onCreate() {
        super.onCreate()
        startForegroundNotification()

        windowManager = getSystemService(WINDOW_SERVICE) as WindowManager
        val density = resources.displayMetrics.density
        savedWidth = (310 * density).toInt()
        savedHeight = (440 * density).toInt()

        val layoutFlag = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            WindowManager.LayoutParams.TYPE_APPLICATION_OVERLAY
        } else {
            @Suppress("DEPRECATION")
            WindowManager.LayoutParams.TYPE_PHONE
        }

        params = WindowManager.LayoutParams(
            savedWidth,
            savedHeight,
            layoutFlag,
            WindowManager.LayoutParams.FLAG_NOT_TOUCH_MODAL,
            PixelFormat.TRANSLUCENT
        ).apply {
            gravity = Gravity.TOP or Gravity.START
            x = 40
            y = 120
        }

        rootLayout = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            background = GradientDrawable().apply {
                setColor(Color.parseColor("#1E1E1E"))
                cornerRadius = 16 * density
                setStroke((1 * density).toInt(), Color.parseColor("#444444"))
            }
        }

        bubbleBtn = ImageView(this).apply {
            setImageResource(R.drawable.ic_browser)
            setColorFilter(Color.WHITE)
            contentDescription = "Abrir Floty"
            scaleType = ImageView.ScaleType.CENTER_INSIDE
            val iconPadding = (12 * density).toInt()
            setPadding(iconPadding, iconPadding, iconPadding, iconPadding)
            visibility = View.GONE
            background = GradientDrawable().apply {
                shape = GradientDrawable.OVAL
                setColor(Color.parseColor("#D97706"))
                setStroke((2 * density).toInt(), Color.WHITE)
            }
            layoutParams = LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT,
                LinearLayout.LayoutParams.MATCH_PARENT
            )
        }

        contentLayout = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            layoutParams = LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT,
                LinearLayout.LayoutParams.MATCH_PARENT
            )
        }

        val topBar = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            setBackgroundColor(Color.parseColor("#2B2B2B"))
            setPadding(12, 8, 12, 8)
            gravity = Gravity.CENTER_VERTICAL
        }

        val dragHandle = TextView(this).apply {
            text = "☰ Floty"
            setTextColor(Color.parseColor("#F59E0B"))
            textSize = 13f
            setPadding(8, 8, 16, 8)
        }

        urlInput = EditText(this).apply {
            hint = "Buscar o URL..."
            setText("https://google.com")
            setTextColor(Color.WHITE)
            setHintTextColor(Color.GRAY)
            textSize = 12f
            isSingleLine = true
            imeOptions = EditorInfo.IME_ACTION_GO
            setBackgroundColor(Color.parseColor("#181818"))
            setPadding(12, 6, 12, 6)
            layoutParams = LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f)
        }

        val btnBack = createTopButton("◀") { if (webView.canGoBack()) webView.goBack() }
        val btnMin = createTopButton("—") { toggleMinimize((48 * density).toInt()) }
        val btnClose = createTopButton("✕") { stopSelf() }

        topBar.addView(dragHandle)
        topBar.addView(urlInput)
        topBar.addView(btnBack)
        topBar.addView(btnMin)
        topBar.addView(btnClose)
        webView = WebView(this).apply {
            layoutParams = LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT,
                0,
                1f
            )
            settings.apply {
                javaScriptEnabled = true
                domStorageEnabled = true
                databaseEnabled = true
                useWideViewPort = true
                loadWithOverviewMode = true
                setSupportZoom(true)
                builtInZoomControls = true
                displayZoomControls = false
                userAgentString = settings.userAgentString.replace("; wv", "")
            }
            CookieManager.getInstance().setAcceptCookie(true)
            CookieManager.getInstance().setAcceptThirdPartyCookies(this, true)
            webViewClient = object : WebViewClient() {
                override fun onPageFinished(view: WebView?, url: String?) {
                    url?.let { urlInput.setText(it) }
                }
            }
            webChromeClient = object : WebChromeClient() {
                override fun onShowFileChooser(
                    webView: WebView?,
                    filePathCallback: ValueCallback<Array<Uri>>?,
                    fileChooserParams: FileChooserParams?
                ): Boolean {
                    if (filePathCallback == null || fileChooserParams == null) return false

                    if (!FileChooserBridge.open(
                            this@FloatingService,
                            filePathCallback,
                            FileChooserBridge.createChooserIntent(fileChooserParams)
                        )
                    ) {
                        Toast.makeText(
                            this@FloatingService,
                            "No se pudo abrir el selector de archivos",
                            Toast.LENGTH_SHORT
                        ).show()
                    }
                    return true
                }
            }
            loadUrl("https://google.com")
        }

        val resizeBar = TextView(this).apply {
            text = "◢"
            setTextColor(Color.GRAY)
            textSize = 12f
            gravity = Gravity.END
            setPadding(0, 0, 12, 4)
        }

        contentLayout.addView(topBar)
        contentLayout.addView(webView)
        contentLayout.addView(resizeBar)

        rootLayout.addView(bubbleBtn)
        rootLayout.addView(contentLayout)

        setupDrag(dragHandle)
        setupDrag(bubbleBtn) { toggleMinimize((48 * density).toInt()) }
        setupResize(resizeBar)

        urlInput.setOnEditorActionListener { _, actionId, _ ->
            if (actionId == EditorInfo.IME_ACTION_GO) {
                var query = urlInput.text.toString().trim()
                if (!query.startsWith("http://") && !query.startsWith("https://")) {
                    query = if (query.contains(".") && !query.contains(" ")) {
                        "https://$query"
                    } else {
                        "https://google.com"
                    }
                }
                webView.loadUrl(query)
                true
            } else false
        }

        windowManager.addView(rootLayout, params)
    }

    private fun createTopButton(label: String, onClick: () -> Unit): Button {
        return Button(this).apply {
            text = label
            setTextColor(Color.WHITE)
            textSize = 12f
            setBackgroundColor(Color.TRANSPARENT)
            setPadding(14, 0, 14, 0)
            minWidth = 0
            minimumWidth = 0
            setOnClickListener { onClick() }
        }
    }

    private fun toggleMinimize(bubbleSize: Int) {
        isMinimized = !isMinimized
        if (isMinimized) {
            savedWidth = params.width
            savedHeight = params.height
            contentLayout.visibility = View.GONE
            bubbleBtn.visibility = View.VISIBLE
            params.width = bubbleSize
            params.height = bubbleSize
            params.flags = WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE
        } else {
            bubbleBtn.visibility = View.GONE
            contentLayout.visibility = View.VISIBLE
            params.width = savedWidth
            params.height = savedHeight
            params.flags = WindowManager.LayoutParams.FLAG_NOT_TOUCH_MODAL
        }
        windowManager.updateViewLayout(rootLayout, params)
    }

    @SuppressLint("ClickableViewAccessibility")
    private fun setupDrag(view: View, onClick: (() -> Unit)? = null) {
        var initialX = 0
        var initialY = 0
        var initialTouchX = 0f
        var initialTouchY = 0f

        view.setOnTouchListener { _, event ->
            when (event.action) {
                MotionEvent.ACTION_DOWN -> {
                    initialX = params.x
                    initialY = params.y
                    initialTouchX = event.rawX
                    initialTouchY = event.rawY
                    true
                }
                MotionEvent.ACTION_MOVE -> {
                    params.x = initialX + (event.rawX - initialTouchX).toInt()
                    params.y = initialY + (event.rawY - initialTouchY).toInt()
                    windowManager.updateViewLayout(rootLayout, params)
                    true
                }
                MotionEvent.ACTION_UP -> {
                    if (Math.abs(event.rawX - initialTouchX) < 10 && Math.abs(event.rawY - initialTouchY) < 10) {
                        onClick?.invoke()
                    }
                    true
                }
                else -> false
            }
        }
    }

    @SuppressLint("ClickableViewAccessibility")
    private fun setupResize(view: View) {
        var initialW = 0
        var initialH = 0
        var initialTouchX = 0f
        var initialTouchY = 0f

        view.setOnTouchListener { _, event ->
            when (event.action) {
                MotionEvent.ACTION_DOWN -> {
                    initialW = params.width
                    initialH = params.height
                    initialTouchX = event.rawX
                    initialTouchY = event.rawY
                    true
                }
                MotionEvent.ACTION_MOVE -> {
                    params.width = maxOf(450, initialW + (event.rawX - initialTouchX).toInt())
                    params.height = maxOf(500, initialH + (event.rawY - initialTouchY).toInt())
                    windowManager.updateViewLayout(rootLayout, params)
                    true
                }
                else -> false
            }
        }
    }

    private fun startForegroundNotification() {
        val channelId = "floty_channel"
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            val channel = NotificationChannel(
                channelId,
                "Floty Navegador Flotante",
                NotificationManager.IMPORTANCE_LOW
            )
            getSystemService(NotificationManager::class.java).createNotificationChannel(channel)
        }
        val notification = NotificationCompat.Builder(this, channelId)
            .setContentTitle("Floty activo")
            .setContentText("Navegador flotante ejecutándose")
            .setSmallIcon(android.R.drawable.ic_menu_compass)
            .build()
        startForeground(1, notification)
    }

    override fun onDestroy() {
        super.onDestroy()
        FileChooserBridge.releasePersistedPermissions(this)
        if (::rootLayout.isInitialized) {
            windowManager.removeView(rootLayout)
        }
    }
}
