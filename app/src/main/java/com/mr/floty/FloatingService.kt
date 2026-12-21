package com.mr.floty

import android.annotation.SuppressLint
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.Service
import android.content.Intent
import android.graphics.Color
import android.graphics.Point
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
import android.view.inputmethod.InputMethodManager
import android.webkit.CookieManager
import android.webkit.WebChromeClient
import android.webkit.ValueCallback
import android.webkit.WebResourceRequest
import android.webkit.WebSettings
import android.webkit.WebView
import android.webkit.WebViewClient
import android.widget.Button
import android.widget.EditText
import android.widget.ImageView
import android.widget.LinearLayout
import android.widget.TextView
import android.widget.Toast
import androidx.core.app.NotificationCompat

class FloatingService : Service() {

    companion object {
        private const val DESKTOP_USER_AGENT =
            "Mozilla/5.0 (X11; Linux x86_64) " +
                "AppleWebKit/537.36 (KHTML, like Gecko) " +
                "Chrome/131.0.0.0 Safari/537.36"
    }

    private lateinit var windowManager: WindowManager
    private lateinit var rootLayout: LinearLayout
    private lateinit var contentLayout: LinearLayout
    private lateinit var bubbleBtn: ImageView
    private lateinit var webView: WebView
    private lateinit var urlInput: EditText
    private lateinit var interactionButton: Button
    private lateinit var desktopButton: Button
    private lateinit var params: WindowManager.LayoutParams
    private var isMinimized = false
    private var isInteractive = true
    private var isMaximized = false
    private var isDesktopMode = false
    private var savedWidth = 750
    private var savedHeight = 1050
    private var previousWidth = 0
    private var previousHeight = 0
    private var previousX = 0
    private var previousY = 0
    private lateinit var mobileUserAgent: String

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
        interactionButton = createTopButton("●") { toggleInteractionMode() }.apply {
            contentDescription = "Modo interactivo"
            minWidth = (36 * density).toInt()
            minimumWidth = (36 * density).toInt()
        }
        val btnMaximize = createTopButton("□") { toggleMaximize() }
        desktopButton = createTopButton("PC") { toggleDesktopMode() }.apply {
            contentDescription = "Vista de computadora"
            minWidth = (44 * density).toInt()
            minimumWidth = (44 * density).toInt()
        }
        val btnMin = createTopButton("—") { toggleMinimize((48 * density).toInt()) }
        val btnClose = createTopButton("✕") { stopSelf() }

        topBar.addView(dragHandle)
        topBar.addView(urlInput)
        topBar.addView(btnBack)
        topBar.addView(interactionButton)
        topBar.addView(btnMaximize)
        topBar.addView(desktopButton)
        topBar.addView(btnMin)
        topBar.addView(btnClose)
        webView = WebView(this).apply {
            setLayerType(View.LAYER_TYPE_HARDWARE, null)
            isFocusable = true
            isFocusableInTouchMode = true
            layoutParams = LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT,
                0,
                1f
            )
            settings.apply {
                javaScriptEnabled = true
                domStorageEnabled = true
                databaseEnabled = true
                allowFileAccess = true
                allowContentAccess = true
                mediaPlaybackRequiresUserGesture = false
                mixedContentMode = WebSettings.MIXED_CONTENT_ALWAYS_ALLOW
                useWideViewPort = true
                loadWithOverviewMode = true
                cacheMode = WebSettings.LOAD_DEFAULT
                setSupportZoom(true)
                builtInZoomControls = true
                displayZoomControls = false
                userAgentString = userAgentString
                    .replace("; wv", "")
                    .replace(
                        Regex(" Version/[^ ]+"),
                        ""
                    )
            }
            mobileUserAgent = settings.userAgentString
            CookieManager.getInstance().setAcceptCookie(true)
            CookieManager.getInstance().setAcceptThirdPartyCookies(this, true)
            webViewClient = object : WebViewClient() {
                override fun shouldOverrideUrlLoading(
                    view: WebView?,
                    request: WebResourceRequest?
                ): Boolean = false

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
            setPadding(8, 0, 8, 0)
            minWidth = 0
            minimumWidth = 0
            setOnClickListener { onClick() }
        }
    }

    private fun toggleInteractionMode() {
        isInteractive = !isInteractive
        interactionButton.text = if (isInteractive) "●" else "○"
        interactionButton.contentDescription =
            if (isInteractive) "Modo interactivo" else "Modo solo ver"
        if (!isInteractive) {
            (getSystemService(INPUT_METHOD_SERVICE) as InputMethodManager)
                .hideSoftInputFromWindow(webView.windowToken, 0)
        }
        updateWindowFlags()
    }

    private fun updateWindowFlags() {
        params.flags = if (isInteractive) {
            WindowManager.LayoutParams.FLAG_NOT_TOUCH_MODAL
        } else {
            WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE or
                WindowManager.LayoutParams.FLAG_NOT_TOUCH_MODAL
        }
        windowManager.updateViewLayout(rootLayout, params)
    }

    private fun toggleDesktopMode() {
        isDesktopMode = !isDesktopMode
        webView.settings.userAgentString =
            if (isDesktopMode) DESKTOP_USER_AGENT else mobileUserAgent
        desktopButton.text = if (isDesktopMode) "MÓVIL" else "PC"
        desktopButton.contentDescription =
            if (isDesktopMode) "Vista móvil" else "Vista de computadora"
        webView.settings.useWideViewPort = true
        webView.settings.loadWithOverviewMode = isDesktopMode
        webView.reload()
        Toast.makeText(
            this,
            if (isDesktopMode) "Vista de computadora activada" else "Vista móvil activada",
            Toast.LENGTH_SHORT
        ).show()
    }

    private fun toggleMaximize() {
        if (isMinimized) return
        if (isMaximized) {
            params.width = previousWidth
            params.height = previousHeight
            params.x = previousX
            params.y = previousY
            isMaximized = false
        } else {
            previousWidth = params.width
            previousHeight = params.height
            previousX = params.x
            previousY = params.y
            val screenSize = Point()
            @Suppress("DEPRECATION")
            windowManager.defaultDisplay.getRealSize(screenSize)
            params.width = screenSize.x
            params.height = screenSize.y
            params.x = 0
            params.y = 0
            isMaximized = true
        }
        savedWidth = params.width
        savedHeight = params.height
        windowManager.updateViewLayout(rootLayout, params)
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
            params.flags = if (isInteractive) {
                WindowManager.LayoutParams.FLAG_NOT_TOUCH_MODAL
            } else {
                WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE or
                    WindowManager.LayoutParams.FLAG_NOT_TOUCH_MODAL
            }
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
        val density = resources.displayMetrics.density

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
                    val screenSize = Point()
                    @Suppress("DEPRECATION")
                    windowManager.defaultDisplay.getRealSize(screenSize)
                    params.width = (initialW + (event.rawX - initialTouchX).toInt())
                        .coerceIn((240 * density).toInt(), screenSize.x)
                    params.height = (initialH + (event.rawY - initialTouchY).toInt())
                        .coerceIn((200 * density).toInt(), screenSize.y)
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
