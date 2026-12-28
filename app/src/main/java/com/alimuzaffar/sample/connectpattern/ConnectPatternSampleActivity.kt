package com.alimuzaffar.sample.connectpattern

import android.os.Bundle
import android.view.LayoutInflater
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.BasicText
import androidx.compose.foundation.verticalScroll
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.painter.Painter
import androidx.compose.ui.res.colorResource
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.viewinterop.AndroidView
import com.alimuzaffar.lib.widgets.ConnectPatternView
import com.alimuzaffar.lib.widgets.compose.ConnectPattern
import com.alimuzaffar.lib.widgets.compose.rememberConnectPatternState
import com.alimuzaffar.lib.widgets.connectpattern.core.ConnectPatternAnimation
import com.alimuzaffar.lib.widgets.connectpattern.core.ConnectPatternDots
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

private const val PAUSE_MILLIS = 1000L

/** Connect three dots or more to see a pattern go out and come back in. */
class ConnectPatternSampleActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        setContent { Sample() }
    }
}

@Composable
private fun Sample() {
    Column(
        Modifier
            .fillMaxSize()
            .background(Color.White)
            .safeDrawingPadding()
            .verticalScroll(rememberScrollState())
            .padding(16.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Title("Compose")
        ComposePattern(ConnectPatternDots.NINE, ConnectPatternAnimation.MIDDLE)
        ComposePattern(
            ConnectPatternDots.FIVE,
            ConnectPatternAnimation.BOTTOM,
            painterResource(R.mipmap.ic_star),
        )
        Title("View")
        ViewPattern()
    }
}

@Composable
private fun ComposePattern(
    dots: ConnectPatternDots,
    animation: ConnectPatternAnimation,
    painter: Painter? = null,
) {
    val state = rememberConnectPatternState(dots, animation, initiallyVisible = false)
    val scope = rememberCoroutineScope()
    var result by remember { mutableStateOf("Connect the dots") }
    LaunchedEffect(state) { state.animateIn() }

    ConnectPattern(
        onPatternEntered = { pattern ->
            result = pattern.joinToString()
            if (pattern.size >= 3) {
                scope.launch {
                    state.animateOut()
                    delay(PAUSE_MILLIS)
                    state.animateIn()
                }
            }
        },
        modifier = Modifier.padding(32.dp).size(236.dp),
        state = state,
        onPatternAbandoned = { result = "Abandoned" },
        dotColor = colorResource(R.color.green),
        dotPainter = painter,
        lineColor = colorResource(R.color.lightGreen),
    )
    BasicText(result)
}

/** The same from an XML layout, for apps that do not use Compose. */
@Composable
private fun ViewPattern() {
    var message by remember { mutableStateOf("Connect the dots") }
    AndroidView(
        modifier = Modifier.size(300.dp),
        factory = { context ->
            val view = LayoutInflater.from(context)
                .inflate(R.layout.view_connect_pattern, null) as ConnectPatternView
            view.setOnConnectPatternListener(object : ConnectPatternView.OnConnectPatternListener {
                override fun onPatternEntered(result: ArrayList<Int>) {
                    message = result.joinToString()
                    if (result.size >= 3) view.animateOut()
                }

                override fun onPatternAbandoned() {
                    message = "Abandoned"
                }

                override fun animateInStart() = Unit
                override fun animateInEnd() = Unit
                override fun animateOutStart() = Unit
                override fun animateOutEnd() = view.animateIn(PAUSE_MILLIS)
            })
            view.animateIn()
            view
        },
    )
    BasicText(message)
}

@Composable
private fun Title(text: String) {
    BasicText(text, style = TextStyle(fontSize = 22.sp, fontWeight = FontWeight.Bold))
}
