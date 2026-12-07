package com.jaafarsaleh.powersback.ui

import android.content.Context
import android.graphics.Color
import android.os.Build
import android.os.Bundle
import android.view.WindowManager
import androidx.activity.ComponentActivity
import androidx.activity.SystemBarStyle
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.animation.core.Easing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicText
import androidx.compose.foundation.text.TextAutoSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.PlatformTextStyle
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.Font
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextDirection
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.TextUnit
import androidx.core.view.WindowCompat
import androidx.core.view.WindowInsetsCompat
import androidx.core.view.WindowInsetsControllerCompat
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.jaafarsaleh.powersback.R
import com.jaafarsaleh.powersback.core.AppLanguage
import com.jaafarsaleh.powersback.core.Monitor
import com.jaafarsaleh.powersback.core.Stage
import com.jaafarsaleh.powersback.data.Prefs
import com.jaafarsaleh.powersback.service.PowerMonitorService
import kotlinx.coroutines.delay
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.hypot
import androidx.compose.ui.graphics.Color as ComposeColor

/** Full-screen alarm shown over the lock screen when the power comes back. */
class AlarmActivity : ComponentActivity() {

    override fun attachBaseContext(newBase: Context) {
        super.attachBaseContext(AppLanguage.wrap(newBase))
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O_MR1) {
            setShowWhenLocked(true)
            setTurnScreenOn(true)
        } else {
            @Suppress("DEPRECATION")
            window.addFlags(WindowManager.LayoutParams.FLAG_SHOW_WHEN_LOCKED or WindowManager.LayoutParams.FLAG_TURN_SCREEN_ON)
        }
        window.addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)
        enableEdgeToEdge(SystemBarStyle.dark(Color.TRANSPARENT), SystemBarStyle.dark(Color.TRANSPARENT))
        // The design shows no status bar; swiping from the top brings it back for a moment.
        WindowCompat.getInsetsController(window, window.decorView).apply {
            systemBarsBehavior = WindowInsetsControllerCompat.BEHAVIOR_SHOW_TRANSIENT_BARS_BY_SWIPE
            hide(WindowInsetsCompat.Type.statusBars())
        }

        setContent {
            val status by Monitor.status.collectAsStateWithLifecycle()
            val settings by Prefs.settings.collectAsStateWithLifecycle()
            // Close as soon as the alarm is stopped or snoozed from anywhere.
            LaunchedEffect(status.stage) {
                if (status.stage != Stage.RINGING) finish()
            }
            RingingScreen(
                showSnooze = settings.snoozeMin > 0,
                onStop = { send(PowerMonitorService.ACTION_STOP_ALARM) },
                onSnooze = { send(PowerMonitorService.ACTION_SNOOZE) },
            )
        }
    }

    private fun send(action: String) {
        PowerMonitorService.send(this, action)
        finish()
    }
}

private val Cairo = FontFamily(Font(R.font.cairo_black, FontWeight.Black))
private val EdgeColor = ComposeColor(0xFF7A1408)
private val StopRed = ComposeColor(0xFFB91C1C)

/** Smooth sine in-out, so the pulse follows (sin(t × 9) + 1) / 2. */
private val SineEasing = Easing { x -> ((1 - cos(PI * x)) / 2).toFloat() }

/**
 * The ringing screen from design-changes/Ringing Screen. Every size is measured on a
 * 480-unit-wide design and scaled to the screen width ([u] = one design unit), so it
 * looks the same on every phone.
 */
@Composable
private fun RingingScreen(showSnooze: Boolean, onStop: () -> Unit, onSnooze: () -> Unit) {
    // 0 → 1 → 0 every 0.70 s (2π ÷ 9): 0.35 s up, 0.35 s down.
    val pulse by rememberInfiniteTransition(label = "pulse").animateFloat(
        initialValue = 0f,
        targetValue = 1f,
        animationSpec = infiniteRepeatable(tween(350, easing = SineEasing), RepeatMode.Reverse),
        label = "pulse",
    )

    BoxWithConstraints(
        Modifier
            .fillMaxSize()
            .drawBehind {
                val center = Offset(size.width * 0.5f, size.height * 0.4f)
                // Reaches the edge colour at the farthest corner.
                val radius = hypot(center.x, size.height - center.y)
                val mid = ComposeColor(red = 255, green = (110 + 40 * pulse).toInt(), blue = 30)
                drawRect(Brush.radialGradient(listOf(mid, EdgeColor), center, radius))
            },
    ) {
        val u = maxWidth / 480f
        val density = LocalDensity.current
        // Text follows the screen width, like the rest of the design.
        fun Dp.sp(): TextUnit = with(density) { toSp() }

        Image(
            painter = painterResource(R.drawable.ringing_icon),
            contentDescription = null,
            modifier = Modifier
                .align(Alignment.TopCenter)
                .offset(y = u * 180)
                .size(u * 200)
                .graphicsLayer {
                    val s = 1f + 0.06f * pulse
                    scaleX = s
                    scaleY = s
                },
        )

        BasicText(
            text = stringResource(R.string.ringing_title),
            style = textStyle((u * 62).sp()).copy(textDirection = TextDirection.Content),
            maxLines = 1,
            // Arabic fits at full size; a longer translation shrinks instead of wrapping.
            autoSize = TextAutoSize.StepBased(maxFontSize = (u * 62).sp()),
            modifier = Modifier
                .align(Alignment.TopCenter)
                .offset(y = u * 410)
                .fillMaxWidth()
                .padding(horizontal = u * 20),
        )

        BasicText(
            text = rememberClock(),
            style = textStyle((u * 120).sp()).copy(textDirection = TextDirection.Ltr),
            modifier = Modifier
                .align(Alignment.TopCenter)
                .offset(y = u * 500),
        )

        // Stop always sits on the right and Snooze on the left, as in the design,
        // whatever the app language.
        CompositionLocalProvider(LocalLayoutDirection provides LayoutDirection.Ltr) {
            Row(
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
                modifier = Modifier
                    .align(Alignment.BottomCenter)
                    .fillMaxWidth()
                    .windowInsetsPadding(WindowInsets.navigationBars)
                    .padding(start = u * 40, end = u * 40, bottom = u * 120),
            ) {
                if (showSnooze) {
                    Pill(
                        text = stringResource(R.string.action_snooze),
                        background = ComposeColor.White.copy(alpha = 0.25f),
                        textColor = ComposeColor.White,
                        u = u,
                        fontSize = (u * 36).sp(),
                        onClick = onSnooze,
                    )
                } else {
                    Spacer(Modifier)
                }
                Pill(
                    text = stringResource(R.string.action_stop),
                    background = ComposeColor.White,
                    textColor = StopRed,
                    u = u,
                    fontSize = (u * 36).sp(),
                    onClick = onStop,
                )
            }
        }
    }
}

@Composable
private fun Pill(
    text: String,
    background: ComposeColor,
    textColor: ComposeColor,
    u: Dp,
    fontSize: TextUnit,
    onClick: () -> Unit,
) {
    val shape = RoundedCornerShape(percent = 50)
    Box(
        Modifier
            .clip(shape)
            .background(background, shape)
            .clickable(onClick = onClick)
            .padding(horizontal = u * 44, vertical = u * 14),
    ) {
        BasicText(text, style = textStyle(fontSize, textColor).copy(textDirection = TextDirection.Content))
    }
}

private fun textStyle(size: TextUnit, color: ComposeColor = ComposeColor.White) = TextStyle(
    color = color,
    fontFamily = Cairo,
    fontWeight = FontWeight.Black,
    fontSize = size,
    textAlign = TextAlign.Center,
    platformStyle = PlatformTextStyle(includeFontPadding = false),
)

/** The current time as h:mm in Latin digits, no AM/PM, updated on every minute change. */
@Composable
private fun rememberClock(): String {
    var now by remember { mutableLongStateOf(System.currentTimeMillis()) }
    LaunchedEffect(Unit) {
        while (true) {
            delay(60_000 - now % 60_000 + 50)
            now = System.currentTimeMillis()
        }
    }
    return remember(now) { SimpleDateFormat("h:mm", Locale.US).format(Date(now)) }
}
