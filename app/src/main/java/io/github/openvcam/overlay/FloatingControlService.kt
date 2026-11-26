package io.github.openvcam.overlay

import android.annotation.SuppressLint
import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.app.Service
import android.content.Context
import android.content.Intent
import android.content.pm.ServiceInfo
import android.content.res.Configuration
import android.graphics.Color
import android.graphics.PixelFormat
import android.graphics.Typeface
import android.graphics.drawable.GradientDrawable
import android.os.Build
import android.os.Handler
import android.os.IBinder
import android.os.Looper
import android.provider.Settings
import android.util.TypedValue
import android.view.Gravity
import android.view.MotionEvent
import android.view.View
import android.view.ViewConfiguration
import android.view.WindowManager
import android.widget.FrameLayout
import android.widget.GridLayout
import android.widget.LinearLayout
import android.widget.TextView
import androidx.core.content.ContextCompat
import androidx.core.graphics.ColorUtils
import io.github.openvcam.ipc.VirtualCameraContract
import io.github.openvcam.R
import io.github.openvcam.model.FramingState
import io.github.openvcam.model.MediaType
import io.github.openvcam.store.FramingRepository
import io.github.openvcam.ui.AppLocaleManager
import io.github.openvcam.ui.MainActivity
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import kotlin.math.abs
import kotlin.math.roundToInt

/**
 * Material You (Monet) themed draggable & collapsible floating control bubble
 * and translucent panel running above camera/QR apps with [WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE].
 */
class FloatingControlService : Service() {

    private data class MonetPalette(
        val surfaceBg: Int,
        val buttonBg: Int,
        val buttonActiveBg: Int,
        val primary: Int,
        val onPrimary: Int,
        val onSurface: Int,
        val onSurfaceMuted: Int,
        val outline: Int,
        val inactiveBg: Int
    )

    private lateinit var windowManager: WindowManager
    private lateinit var layoutParams: WindowManager.LayoutParams
    private lateinit var palette: MonetPalette

    private var rootContainer: FrameLayout? = null
    private var bubbleView: TextView? = null
    private var panelView: LinearLayout? = null
    private var toggleButton: TextView? = null
    private var statusText: TextView? = null
    private var alphaButton: TextView? = null
    private var videoRow: LinearLayout? = null
    private var playPauseBtn: TextView? = null
    private var speedBtn: TextView? = null
    private var freezeBtn: TextView? = null
    private var playlistRow: LinearLayout? = null
    private var playlistToggleBtn: TextView? = null
    private var hookBannerText: TextView? = null
    private var hookReopenBtn: TextView? = null
    private val presetButtons = mutableMapOf<Int, TextView>()

    private val mainHandler = Handler(Looper.getMainLooper())
    private val serviceScope = CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate)

    private var expanded = false
    private var alphaIndex = 0
    private val alphaLevels = floatArrayOf(0.96f, 0.74f, 0.50f)

    override fun attachBaseContext(newBase: Context) {
        super.attachBaseContext(AppLocaleManager.wrapContext(newBase))
    }

    override fun onBind(intent: Intent?): IBinder? = null

    override fun onCreate() {
        super.onCreate()
        FramingRepository.ensureInitialized(this)
        windowManager = getSystemService(WINDOW_SERVICE) as WindowManager
        palette = resolveMonetPalette()
        startForegroundCompat()
    }

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        when (intent?.action) {
            ACTION_STOP -> {
                stopSelf()
                return START_NOT_STICKY
            }
            ACTION_EXPAND -> {
                if (rootContainer == null) attachOverlayIfPermitted()
                setExpanded(true)
            }
            ACTION_COLLAPSE -> {
                if (rootContainer == null) attachOverlayIfPermitted()
                setExpanded(false)
            }
            else -> {
                if (!attachOverlayIfPermitted()) {
                    stopSelf()
                    return START_NOT_STICKY
                }
            }
        }
        return START_STICKY
    }

    override fun onDestroy() {
        serviceScope.cancel()
        mainHandler.removeCallbacksAndMessages(null)
        rootContainer?.let { view ->
            runCatching { windowManager.removeView(view) }
        }
        rootContainer = null
        _isRunning.value = false
        super.onDestroy()
    }

    private fun resolveMonetPalette(): MonetPalette {
        val isDark = (resources.configuration.uiMode and Configuration.UI_MODE_NIGHT_MASK) ==
            Configuration.UI_MODE_NIGHT_YES

        return if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
            if (isDark) {
                val primary = ContextCompat.getColor(this, android.R.color.system_accent1_200)
                val onPrimary = ContextCompat.getColor(this, android.R.color.system_accent1_800)
                val primaryContainer = ContextCompat.getColor(this, android.R.color.system_accent1_700)
                val surface = ContextCompat.getColor(this, android.R.color.system_neutral1_900)
                val surfaceHigh = ContextCompat.getColor(this, android.R.color.system_neutral1_800)
                val onSurface = ContextCompat.getColor(this, android.R.color.system_neutral1_100)
                val muted = ContextCompat.getColor(this, android.R.color.system_neutral2_300)
                val outline = ContextCompat.getColor(this, android.R.color.system_neutral2_700)
                MonetPalette(
                    surfaceBg = ColorUtils.setAlphaComponent(surface, 236),
                    buttonBg = surfaceHigh,
                    buttonActiveBg = primaryContainer,
                    primary = primary,
                    onPrimary = onPrimary,
                    onSurface = onSurface,
                    onSurfaceMuted = muted,
                    outline = outline,
                    inactiveBg = ColorUtils.setAlphaComponent(surfaceHigh, 190)
                )
            } else {
                val primary = ContextCompat.getColor(this, android.R.color.system_accent1_600)
                val onPrimary = Color.WHITE
                val primaryContainer = ContextCompat.getColor(this, android.R.color.system_accent1_100)
                val surface = ContextCompat.getColor(this, android.R.color.system_neutral1_50)
                val surfaceHigh = ContextCompat.getColor(this, android.R.color.system_neutral1_100)
                val onSurface = ContextCompat.getColor(this, android.R.color.system_neutral1_900)
                val muted = ContextCompat.getColor(this, android.R.color.system_neutral2_600)
                val outline = ContextCompat.getColor(this, android.R.color.system_neutral2_200)
                MonetPalette(
                    surfaceBg = ColorUtils.setAlphaComponent(surface, 240),
                    buttonBg = surfaceHigh,
                    buttonActiveBg = primaryContainer,
                    primary = primary,
                    onPrimary = onPrimary,
                    onSurface = onSurface,
                    onSurfaceMuted = muted,
                    outline = outline,
                    inactiveBg = ColorUtils.setAlphaComponent(surfaceHigh, 200)
                )
            }
        } else {
            MonetPalette(
                surfaceBg = 0xEC111827.toInt(),
                buttonBg = 0xFF1E293B.toInt(),
                buttonActiveBg = 0xFF004D66.toInt(),
                primary = 0xFF7DD3FC.toInt(),
                onPrimary = 0xFF003547.toInt(),
                onSurface = 0xFFF1F5F9.toInt(),
                onSurfaceMuted = 0xFF94A3B8.toInt(),
                outline = 0xFF334155.toInt(),
                inactiveBg = 0xFF334155.toInt()
            )
        }
    }

    private fun startForegroundCompat() {
        val nm = getSystemService(NOTIFICATION_SERVICE) as NotificationManager
        val channel = NotificationChannel(
            CHANNEL_ID,
            getString(R.string.overlay_notif_channel_name),
            NotificationManager.IMPORTANCE_LOW
        ).apply {
            description = getString(R.string.overlay_notif_channel_desc)
            setShowBadge(false)
        }
        nm.createNotificationChannel(channel)

        val openIntent = PendingIntent.getActivity(
            this,
            0,
            Intent(this, MainActivity::class.java).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK),
            PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT
        )
        val stopIntent = PendingIntent.getService(
            this,
            1,
            Intent(this, FloatingControlService::class.java).setAction(ACTION_STOP),
            PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT
        )

        val notification = Notification.Builder(this, CHANNEL_ID)
            .setSmallIcon(R.drawable.ic_launcher)
            .setContentTitle(getString(R.string.overlay_notif_title))
            .setContentText(getString(R.string.overlay_notif_text))
            .setContentIntent(openIntent)
            .addAction(Notification.Action.Builder(null, getString(R.string.overlay_action_stop), stopIntent).build())
            .setOngoing(true)
            .build()

        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.UPSIDE_DOWN_CAKE) {
            startForeground(
                NOTIF_ID,
                notification,
                ServiceInfo.FOREGROUND_SERVICE_TYPE_SPECIAL_USE
            )
        } else {
            startForeground(NOTIF_ID, notification)
        }
    }

    private fun attachOverlayIfPermitted(): Boolean {
        if (!Settings.canDrawOverlays(this)) return false
        if (rootContainer != null) return true

        val prefs = getSharedPreferences(OVERLAY_PREFS, Context.MODE_PRIVATE)
        val savedX = prefs.getInt(KEY_X, dp(16))
        val savedY = prefs.getInt(KEY_Y, dp(180))
        alphaIndex = prefs.getInt(KEY_ALPHA_IDX, 0).coerceIn(0, alphaLevels.lastIndex)

        layoutParams = WindowManager.LayoutParams(
            WindowManager.LayoutParams.WRAP_CONTENT,
            WindowManager.LayoutParams.WRAP_CONTENT,
            WindowManager.LayoutParams.TYPE_APPLICATION_OVERLAY,
            WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE or
                WindowManager.LayoutParams.FLAG_LAYOUT_IN_SCREEN,
            PixelFormat.TRANSLUCENT
        ).apply {
            gravity = Gravity.TOP or Gravity.START
            x = savedX
            y = savedY
        }

        val container = FrameLayout(this)
        val bubble = buildBubbleView()
        val panel = buildPanelView()
        panel.visibility = View.GONE

        container.addView(bubble)
        container.addView(panel)
        container.alpha = alphaLevels[alphaIndex]

        rootContainer = container
        bubbleView = bubble
        panelView = panel

        windowManager.addView(container, layoutParams)
        _isRunning.value = true

        serviceScope.launch {
            var previous: FramingState? = null
            FramingRepository.state.collect { st ->
                val old = previous
                updateUiFromState(st, old)
                if (st.enabled != old?.enabled || st.imageVersion != old?.imageVersion) updateHookBanner()
                previous = st
            }
        }
        serviceScope.launch {
            FramingRepository.presets.collect {
                updatePresetButtons()
            }
        }
        serviceScope.launch {
            FramingRepository.activePresetSlot.collect {
                updatePresetButtons()
            }
        }
        serviceScope.launch {
            FramingRepository.playlist.collect {
                updatePlaylistControls()
            }
        }
        serviceScope.launch {
            FramingRepository.playlistActive.collect {
                updatePlaylistControls()
            }
        }
        serviceScope.launch {
            FramingRepository.activeHookPackage.collect {
                updateHookBanner()
            }
        }
        serviceScope.launch {
            FramingRepository.activeHookResolution.collect {
                updateHookBanner()
            }
        }
        serviceScope.launch {
            FramingRepository.xposedServiceConnected.collect {
                updateHookBanner()
            }
        }
        return true
    }

    @SuppressLint("ClickableViewAccessibility")
    private fun buildBubbleView(): TextView {
        val size = dp(52)
        return TextView(this).apply {
            layoutParams = FrameLayout.LayoutParams(size, size)
            text = getString(R.string.overlay_bubble_label)
            gravity = Gravity.CENTER
            setTextColor(palette.onPrimary)
            setTextSize(TypedValue.COMPLEX_UNIT_SP, 14f)
            typeface = Typeface.create("sans-serif-medium", Typeface.BOLD)
            background = GradientDrawable().apply {
                shape = GradientDrawable.OVAL
                setColor(palette.primary)
                setStroke(dp(1), palette.outline)
            }
            elevation = dp(6).toFloat()
            attachDragListener(this, onClick = { setExpanded(true) })
        }
    }

    @SuppressLint("ClickableViewAccessibility")
    private fun buildPanelView(): LinearLayout {
        val panel = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(dp(12), dp(10), dp(12), dp(12))
            background = GradientDrawable().apply {
                cornerRadius = dp(24).toFloat()
                setColor(palette.surfaceBg)
                setStroke(dp(1), palette.outline)
            }
            elevation = dp(10).toFloat()
        }

        // Header (draggable handle + opacity + collapse + close)
        val header = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
            setPadding(dp(4), dp(2), dp(2), dp(8))
        }
        val title = TextView(this).apply {
            text = getString(R.string.app_name)
            setTextColor(palette.onSurface)
            setTextSize(TypedValue.COMPLEX_UNIT_SP, 14f)
            typeface = Typeface.create("sans-serif-medium", Typeface.BOLD)
            layoutParams = LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f)
        }
        val alphaBtn = makeMiniHeaderButton("α") {
            alphaIndex = (alphaIndex + 1) % alphaLevels.size
            rootContainer?.alpha = alphaLevels[alphaIndex]
            getSharedPreferences(OVERLAY_PREFS, Context.MODE_PRIVATE)
                .edit().putInt(KEY_ALPHA_IDX, alphaIndex).apply()
            updateAlphaLabel()
        }
        alphaButton = alphaBtn

        val collapseBtn = makeMiniHeaderButton("—") { setExpanded(false) }
        val closeBtn = makeMiniHeaderButton("×") { stopSelf() }

        header.addView(title)
        header.addView(alphaBtn)
        header.addView(collapseBtn)
        header.addView(closeBtn)
        attachDragListener(header, onClick = null)
        panel.addView(header)

        // Status + ON/OFF pill row
        val statusRow = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
            setPadding(dp(2), 0, dp(2), dp(8))
        }
        val toggle = TextView(this).apply {
            text = getString(R.string.overlay_state_on)
            gravity = Gravity.CENTER
            setTextSize(TypedValue.COMPLEX_UNIT_SP, 12f)
            typeface = Typeface.create("sans-serif-medium", Typeface.BOLD)
            setPadding(dp(14), dp(6), dp(14), dp(6))
            setOnClickListener {
                FramingRepository.update(clearPresetHighlight = false) { it.copy(enabled = !it.enabled) }
            }
        }
        toggleButton = toggle

        val status = TextView(this).apply {
            text = "100% · 0°"
            setTextColor(palette.onSurfaceMuted)
            setTextSize(TypedValue.COMPLEX_UNIT_SP, 12f)
            setPadding(dp(10), 0, 0, 0)
        }
        statusText = status

        statusRow.addView(toggle)
        statusRow.addView(status)
        panel.addView(statusRow)

        // Smart Hook Status Banner (live target indicator or Reopen helper)
        val banner = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
            setPadding(dp(8), dp(5), dp(6), dp(5))
            background = GradientDrawable().apply {
                cornerRadius = dp(12).toFloat()
                setColor(palette.buttonBg)
            }
            layoutParams = LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT,
                LinearLayout.LayoutParams.WRAP_CONTENT
            ).apply {
                bottomMargin = dp(6)
            }
        }
        val bannerTxt = TextView(this).apply {
            text = getString(R.string.overlay_hook_reopen_hint)
            setTextColor(palette.onSurfaceMuted)
            setTextSize(TypedValue.COMPLEX_UNIT_SP, 11f)
            maxLines = 2
            layoutParams = LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f)
        }
        val reopenBtn = TextView(this).apply {
            text = getString(R.string.overlay_action_reopen)
            gravity = Gravity.CENTER
            setTextColor(palette.onPrimary)
            setTextSize(TypedValue.COMPLEX_UNIT_SP, 11f)
            typeface = Typeface.create("sans-serif-medium", Typeface.BOLD)
            setPadding(dp(8), dp(3), dp(8), dp(3))
            background = GradientDrawable().apply {
                cornerRadius = dp(10).toFloat()
                setColor(palette.primary)
            }
            setOnClickListener { triggerReopenTarget() }
        }
        hookBannerText = bannerTxt
        hookReopenBtn = reopenBtn
        banner.addView(bannerTxt)
        banner.addView(reopenBtn)
        panel.addView(banner)
        updateHookBanner()

        // 3x3 Framing Grid
        val grid = GridLayout(this).apply {
            columnCount = 3
            rowCount = 3
        }
        grid.addView(makeControlButton("−", repeat = true) {
            FramingRepository.update { it.copy(zoom = it.zoom - ZOOM_STEP) }
        })
        grid.addView(makeControlButton("↑", repeat = true) {
            FramingRepository.update { it.copy(vertical = it.vertical - PAN_STEP) }
        })
        grid.addView(makeControlButton("+", repeat = true) {
            FramingRepository.update { it.copy(zoom = it.zoom + ZOOM_STEP) }
        })

        grid.addView(makeControlButton("←", repeat = true) {
            FramingRepository.update { it.copy(horizontal = it.horizontal - PAN_STEP) }
        })
        grid.addView(makeControlButton("◎", repeat = false) {
            FramingRepository.resetFraming()
        })
        grid.addView(makeControlButton("→", repeat = true) {
            FramingRepository.update { it.copy(horizontal = it.horizontal + PAN_STEP) }
        })

        grid.addView(makeControlButton("90°", repeat = false) {
            FramingRepository.update { it.rotatedBy90() }
        })
        grid.addView(makeControlButton("↓", repeat = true) {
            FramingRepository.update { it.copy(vertical = it.vertical + PAN_STEP) }
        })
        grid.addView(makeControlButton("⇆", repeat = false) {
            FramingRepository.update { it.copy(mirror = !it.mirror) }
        })

        panel.addView(grid)

        // Preset row: P1..P4
        val presetRow = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            layoutParams = LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT,
                LinearLayout.LayoutParams.WRAP_CONTENT
            ).apply {
                topMargin = dp(6)
            }
        }
        presetButtons.clear()
        for (slot in 1..4) {
            val pBtn = TextView(this).apply {
                text = "P$slot"
                gravity = Gravity.CENTER
                setTextSize(TypedValue.COMPLEX_UNIT_SP, 12f)
                typeface = Typeface.create("sans-serif-medium", Typeface.BOLD)
                layoutParams = LinearLayout.LayoutParams(0, dp(36), 1f).apply {
                    if (slot > 1) marginStart = dp(4)
                }
                setOnClickListener {
                    if (FramingRepository.presets.value.containsKey(slot)) {
                        FramingRepository.applyPreset(this@FloatingControlService, slot)
                    } else {
                        FramingRepository.savePreset(slot)
                    }
                }
                setOnLongClickListener {
                    FramingRepository.savePreset(slot)
                    true
                }
            }
            presetButtons[slot] = pBtn
            presetRow.addView(pBtn)
        }
        panel.addView(presetRow)
        updatePresetButtons()

        // Video controls row (only visible when MP4 active): -5s, Play/Pause, +5s, Speed, Freeze
        val vRow = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            visibility = View.GONE
            layoutParams = LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT,
                LinearLayout.LayoutParams.WRAP_CONTENT
            ).apply {
                topMargin = dp(6)
            }
        }
        val seekBack = makeVideoMiniButton("⏪") {
            FramingRepository.seekVideoBy(-5_000L)
        }
        val pp = makeVideoMiniButton("⏸") {
            FramingRepository.update(clearPresetHighlight = false) { it.copy(playing = !it.playing) }
        }
        val seekFwd = makeVideoMiniButton("⏩") {
            FramingRepository.seekVideoBy(5_000L)
        }
        val spd = makeVideoMiniButton("1×") {
            val speeds = listOf(0.5f, 1.0f, 1.25f, 1.5f, 2.0f)
            val cur = FramingRepository.state.value.playbackSpeed
            val idx = speeds.indexOfFirst { abs(it - cur) < 0.05f }
            val next = speeds[(idx + 1) % speeds.size]
            FramingRepository.update(clearPresetHighlight = false) { it.copy(playbackSpeed = next) }
        }
        val frz = makeVideoMiniButton("❄") {
            FramingRepository.update(clearPresetHighlight = false) { it.copy(freezeFrame = !it.freezeFrame) }
        }
        playPauseBtn = pp
        speedBtn = spd
        freezeBtn = frz
        vRow.addView(seekBack)
        vRow.addView(pp)
        vRow.addView(seekFwd)
        vRow.addView(spd)
        vRow.addView(frz)
        videoRow = vRow
        panel.addView(vRow)

        // Playlist controls row (only visible when playlist is non-empty)
        val plRow = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            visibility = View.GONE
            layoutParams = LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT,
                LinearLayout.LayoutParams.WRAP_CONTENT
            ).apply {
                topMargin = dp(6)
            }
        }
        val plPrev = makeVideoMiniButton("⏮") {
            FramingRepository.playlistPrev(this@FloatingControlService)
        }
        val plToggle = makeVideoMiniButton("▶ ${getString(R.string.overlay_playlist_short)}") {
            FramingRepository.setPlaylistActive(
                this@FloatingControlService,
                !FramingRepository.playlistActive.value
            )
        }
        val plNext = makeVideoMiniButton("⏭") {
            FramingRepository.playlistNext(this@FloatingControlService)
        }
        playlistToggleBtn = plToggle
        plRow.addView(plPrev)
        plRow.addView(plToggle)
        plRow.addView(plNext)
        playlistRow = plRow
        panel.addView(plRow)
        updatePlaylistControls()

        // Footer button
        val openAppBtn = TextView(this).apply {
            text = getString(R.string.overlay_open_studio)
            gravity = Gravity.CENTER
            setTextColor(palette.primary)
            setTextSize(TypedValue.COMPLEX_UNIT_SP, 12f)
            typeface = Typeface.create("sans-serif-medium", Typeface.BOLD)
            setPadding(dp(8), dp(8), dp(8), dp(8))
            background = GradientDrawable().apply {
                cornerRadius = dp(14).toFloat()
                setColor(palette.buttonBg)
            }
            layoutParams = LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT,
                LinearLayout.LayoutParams.WRAP_CONTENT
            ).apply {
                topMargin = dp(8)
            }
            setOnClickListener {
                startActivity(
                    Intent(this@FloatingControlService, MainActivity::class.java)
                        .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_SINGLE_TOP)
                )
            }
        }
        panel.addView(openAppBtn)

        updateAlphaLabel()
        return panel
    }

    private fun makeVideoMiniButton(label: String, onClick: () -> Unit): TextView {
        return TextView(this).apply {
            text = label
            gravity = Gravity.CENTER
            setTextColor(palette.onSurface)
            setTextSize(TypedValue.COMPLEX_UNIT_SP, 12f)
            typeface = Typeface.create("sans-serif-medium", Typeface.BOLD)
            layoutParams = LinearLayout.LayoutParams(0, dp(36), 1f).apply {
                marginEnd = dp(4)
            }
            background = GradientDrawable().apply {
                cornerRadius = dp(12).toFloat()
                setColor(palette.buttonBg)
            }
            setOnClickListener { onClick() }
        }
    }

    private fun makeMiniHeaderButton(label: String, onClick: () -> Unit): TextView {
        return TextView(this).apply {
            text = label
            gravity = Gravity.CENTER
            setTextColor(palette.onSurfaceMuted)
            setTextSize(TypedValue.COMPLEX_UNIT_SP, 13f)
            typeface = Typeface.DEFAULT_BOLD
            val sz = dp(30)
            layoutParams = LinearLayout.LayoutParams(sz, sz).apply {
                marginStart = dp(4)
            }
            background = GradientDrawable().apply {
                shape = GradientDrawable.OVAL
                setColor(palette.buttonBg)
            }
            setOnClickListener { onClick() }
        }
    }

    @SuppressLint("ClickableViewAccessibility")
    private fun makeControlButton(label: String, repeat: Boolean, action: () -> Unit): TextView {
        val btn = TextView(this).apply {
            text = label
            gravity = Gravity.CENTER
            setTextColor(palette.onSurface)
            setTextSize(TypedValue.COMPLEX_UNIT_SP, 15f)
            typeface = Typeface.create("sans-serif-medium", Typeface.BOLD)
            val lp = GridLayout.LayoutParams().apply {
                width = dp(52)
                height = dp(44)
                setMargins(dp(3), dp(3), dp(3), dp(3))
            }
            layoutParams = lp
            background = GradientDrawable().apply {
                cornerRadius = dp(14).toFloat()
                setColor(palette.buttonBg)
            }
        }

        if (!repeat) {
            btn.setOnClickListener { action() }
            return btn
        }

        val repeater = object : Runnable {
            override fun run() {
                action()
                mainHandler.postDelayed(this, REPEAT_INTERVAL_MS)
            }
        }
        btn.setOnTouchListener { v, event ->
            when (event.actionMasked) {
                MotionEvent.ACTION_DOWN -> {
                    v.isPressed = true
                    action()
                    mainHandler.postDelayed(repeater, REPEAT_INITIAL_DELAY_MS)
                    true
                }
                MotionEvent.ACTION_UP, MotionEvent.ACTION_CANCEL -> {
                    v.isPressed = false
                    mainHandler.removeCallbacks(repeater)
                    true
                }
                else -> false
            }
        }
        return btn
    }

    @SuppressLint("ClickableViewAccessibility")
    private fun attachDragListener(target: View, onClick: (() -> Unit)?) {
        val touchSlop = ViewConfiguration.get(this).scaledTouchSlop
        var startX = 0
        var startY = 0
        var downRawX = 0f
        var downRawY = 0f
        var moved = false

        target.setOnTouchListener { _, event ->
            when (event.actionMasked) {
                MotionEvent.ACTION_DOWN -> {
                    startX = layoutParams.x
                    startY = layoutParams.y
                    downRawX = event.rawX
                    downRawY = event.rawY
                    moved = false
                    true
                }
                MotionEvent.ACTION_MOVE -> {
                    val dx = (event.rawX - downRawX).roundToInt()
                    val dy = (event.rawY - downRawY).roundToInt()
                    if (!moved && (abs(dx) > touchSlop || abs(dy) > touchSlop)) {
                        moved = true
                    }
                    if (moved) {
                        layoutParams.x = (startX + dx).coerceAtLeast(0)
                        layoutParams.y = (startY + dy).coerceAtLeast(0)
                        rootContainer?.let { runCatching { windowManager.updateViewLayout(it, layoutParams) } }
                    }
                    true
                }
                MotionEvent.ACTION_UP -> {
                    if (moved) {
                        getSharedPreferences(OVERLAY_PREFS, Context.MODE_PRIVATE).edit()
                            .putInt(KEY_X, layoutParams.x)
                            .putInt(KEY_Y, layoutParams.y)
                            .apply()
                    } else {
                        onClick?.invoke()
                    }
                    true
                }
                else -> false
            }
        }
    }

    private fun setExpanded(expand: Boolean) {
        expanded = expand
        bubbleView?.visibility = if (expand) View.GONE else View.VISIBLE
        panelView?.visibility = if (expand) View.VISIBLE else View.GONE
        rootContainer?.let { runCatching { windowManager.updateViewLayout(it, layoutParams) } }
    }

    private fun updateUiFromState(state: FramingState, previous: FramingState?) {
        val isOn = state.enabled
        if (isOn != previous?.enabled) {
            toggleButton?.apply {
                text = getString(if (isOn) R.string.overlay_state_on else R.string.overlay_state_off)
                setTextColor(if (isOn) palette.onPrimary else palette.onSurfaceMuted)
                background = GradientDrawable().apply {
                    cornerRadius = dp(100).toFloat()
                    setColor(if (isOn) palette.primary else palette.inactiveBg)
                }
            }
            bubbleView?.apply {
                setTextColor(if (isOn) palette.onPrimary else palette.onSurfaceMuted)
                background = GradientDrawable().apply {
                    shape = GradientDrawable.OVAL
                    setColor(if (isOn) palette.primary else palette.inactiveBg)
                    setStroke(dp(1), palette.outline)
                }
            }
        }
        val zoomPct = (state.zoom * 100f).roundToInt()
        val rotInt = state.rotationDegrees.roundToInt() % 360
        if (previous == null || zoomPct != (previous.zoom * 100f).roundToInt() ||
            rotInt != previous.rotationDegrees.roundToInt() % 360 || state.mirror != previous.mirror) {
            val mirrorTag = if (state.mirror) " · ${getString(R.string.badge_mirror_short)}" else ""
            statusText?.text = "$zoomPct% · $rotInt°$mirrorTag"
        }

        val isVideo = state.mediaType == MediaType.VIDEO
        val sourceChanged = state.mediaType != previous?.mediaType
        if (sourceChanged) videoRow?.visibility = if (isVideo) View.VISIBLE else View.GONE
        if (isVideo) {
            if (sourceChanged || state.playing != previous?.playing) playPauseBtn?.text = if (state.playing) "⏸" else "▶"
            if (sourceChanged || state.playbackSpeed != previous?.playbackSpeed) speedBtn?.text = "${state.playbackSpeed}×"
            if (sourceChanged || state.freezeFrame != previous?.freezeFrame) freezeBtn?.apply {
                setTextColor(if (state.freezeFrame) palette.onPrimary else palette.onSurface)
                background = GradientDrawable().apply {
                    cornerRadius = dp(12).toFloat()
                    setColor(if (state.freezeFrame) palette.primary else palette.buttonBg)
                }
            }
        }
    }

    private fun updateAlphaLabel() {
        val pct = (alphaLevels[alphaIndex] * 100f).roundToInt()
        alphaButton?.contentDescription = getString(R.string.overlay_opacity_cd, pct)
    }

    private fun updateHookBanner() {
        val xposedOk = FramingRepository.xposedServiceConnected.value
        val activePkg = FramingRepository.activeHookPackage.value
        val res = FramingRepository.activeHookResolution.value

        when {
            !FramingRepository.state.value.enabled -> {
                hookBannerText?.text = getString(R.string.status_paused)
                hookBannerText?.setTextColor(palette.onSurfaceMuted)
                hookReopenBtn?.visibility = View.GONE
            }
            activePkg != null -> {
                val appLabel = activePkg.substringAfterLast('.').replaceFirstChar { it.uppercase() }
                hookBannerText?.apply {
                    text = if (res != null) {
                        getString(R.string.overlay_hook_live_res, appLabel, res)
                    } else {
                        getString(R.string.overlay_hook_live, appLabel)
                    }
                    setTextColor(palette.primary)
                }
                hookReopenBtn?.visibility = View.GONE
            }
            !xposedOk -> {
                hookBannerText?.apply {
                    text = getString(R.string.overlay_hook_lsposed_off)
                    setTextColor(palette.onSurfaceMuted)
                }
                hookReopenBtn?.visibility = View.GONE
            }
            else -> {
                hookBannerText?.apply {
                    text = getString(R.string.overlay_hook_reopen_hint)
                    setTextColor(palette.onSurfaceMuted)
                }
                hookReopenBtn?.visibility =
                    if (FramingRepository.scopedPackages.value.size == 1) View.VISIBLE else View.GONE
            }
        }
    }

    private fun triggerReopenTarget() {
        val targetPkg = FramingRepository.scopedPackages.value.singleOrNull() ?: return
        runCatching {
            val launch = packageManager.getLaunchIntentForPackage(targetPkg)
            if (launch != null) {
                // Make the provider visible only to the explicitly opened scoped app.
                grantUriPermission(targetPkg, VirtualCameraContract.STATUS_VISIBILITY_URI,
                    Intent.FLAG_GRANT_READ_URI_PERMISSION)
                launch.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                startActivity(launch)
            }
        }
    }

    private fun updatePlaylistControls() {
        val list = FramingRepository.playlist.value
        val active = FramingRepository.playlistActive.value
        playlistRow?.visibility = if (list.isNotEmpty()) View.VISIBLE else View.GONE
        playlistToggleBtn?.apply {
            val tag = getString(R.string.overlay_playlist_short)
            text = if (active) "⏹ $tag" else "▶ $tag"
            setTextColor(if (active) palette.onPrimary else palette.onSurface)
            background = GradientDrawable().apply {
                cornerRadius = dp(12).toFloat()
                setColor(if (active) palette.primary else palette.buttonBg)
            }
        }
    }

    private fun updatePresetButtons() {
        val saved = FramingRepository.presets.value
        val activeSlot = FramingRepository.activePresetSlot.value
        for ((slot, btn) in presetButtons) {
            val hasData = saved.containsKey(slot)
            val isActive = activeSlot == slot
            btn.setTextColor(
                when {
                    isActive -> palette.onPrimary
                    hasData -> palette.onSurface
                    else -> palette.onSurfaceMuted
                }
            )
            btn.background = GradientDrawable().apply {
                cornerRadius = dp(12).toFloat()
                setColor(
                    when {
                        isActive -> palette.primary
                        hasData -> palette.buttonActiveBg
                        else -> palette.buttonBg
                    }
                )
            }
        }
    }

    private fun dp(value: Int): Int =
        (value * resources.displayMetrics.density).roundToInt()

    companion object {
        private const val CHANNEL_ID = "openvcam_floating_controls"
        private const val NOTIF_ID = 1001
        private const val OVERLAY_PREFS = "openvcam_overlay"
        private const val KEY_X = "x"
        private const val KEY_Y = "y"
        private const val KEY_ALPHA_IDX = "alpha_idx"

        private const val PAN_STEP = 0.04f
        private const val ZOOM_STEP = 0.10f
        private const val REPEAT_INITIAL_DELAY_MS = 260L
        private const val REPEAT_INTERVAL_MS = 60L

        const val ACTION_START = "io.github.openvcam.overlay.START"
        const val ACTION_STOP = "io.github.openvcam.overlay.STOP"
        const val ACTION_EXPAND = "io.github.openvcam.overlay.EXPAND"
        const val ACTION_COLLAPSE = "io.github.openvcam.overlay.COLLAPSE"

        private val _isRunning = MutableStateFlow(false)
        val isRunning: StateFlow<Boolean> = _isRunning.asStateFlow()

        fun start(context: Context) {
            val intent = Intent(context, FloatingControlService::class.java).setAction(ACTION_START)
            context.startForegroundService(intent)
        }

        fun stop(context: Context) {
            val intent = Intent(context, FloatingControlService::class.java).setAction(ACTION_STOP)
            context.startService(intent)
        }
    }
}
