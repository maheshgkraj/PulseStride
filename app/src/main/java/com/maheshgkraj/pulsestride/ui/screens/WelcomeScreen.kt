package com.maheshgkraj.pulsestride.ui.screens

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.material3.Text
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.maheshgkraj.pulsestride.data.MotivationBank
import kotlinx.coroutines.delay
import java.time.LocalDate
import java.time.LocalTime

@Composable
fun WelcomeScreen(onDone: () -> Unit) {
    val context = LocalContext.current
    val card = remember { MotivationBank.pickRandomCard() }

    // Uses welcome_1 ... welcome_7 photos if present, one per day
    val photo = remember {
        val photos = (1..7)
            .map { context.resources.getIdentifier("welcome_$it", "drawable", context.packageName) }
            .filter { it != 0 }
        if (photos.isEmpty()) null else photos[LocalDate.now().dayOfYear % photos.size]
    }

    val greeting = remember {
        when (LocalTime.now().hour) {
            in 5..11 -> "Good morning"
            in 12..16 -> "Good afternoon"
            else -> "Good evening"
        }
    }

    val fade = remember { Animatable(0f) }
    val done by rememberUpdatedState(onDone)
    LaunchedEffect(Unit) {
        fade.animateTo(1f, tween(900))
        delay(3000)
        done()
    }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(Color(0xFF0B1120))
            .clickable { done() }
    ) {
        if (photo != null) {
            Image(
                painter = painterResource(photo),
                contentDescription = null,
                contentScale = ContentScale.Crop,
                modifier = Modifier.fillMaxSize()
            )
        } else {
            SunriseScene()
        }

        // Dark overlay so the text stays readable
        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(
                    Brush.verticalGradient(
                        listOf(Color(0x66000000), Color.Transparent, Color(0xE6000000))
                    )
                )
        )

        Column(
            modifier = Modifier
                .fillMaxSize()
                .systemBarsPadding()
                .padding(28.dp)
                .alpha(fade.value),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.SpaceBetween
        ) {
            Column(horizontalAlignment = Alignment.CenterHorizontally) {
                Text("PulseStride", color = Color.White, fontSize = 28.sp, fontWeight = FontWeight.Bold)
                Text(greeting, color = Color.White.copy(alpha = 0.85f), fontSize = 16.sp)
            }
            Column(horizontalAlignment = Alignment.CenterHorizontally) {
                Text(
                    text = "\"${card.quote}\"",
                    color = Color.White,
                    fontSize = 24.sp,
                    lineHeight = 32.sp,
                    fontWeight = FontWeight.SemiBold,
                    textAlign = TextAlign.Center
                )
                Spacer(Modifier.height(10.dp))
                Text(card.author, color = Color.White.copy(alpha = 0.75f), fontSize = 14.sp)
                Spacer(Modifier.height(32.dp))
                Text("Tap to continue", color = Color.White.copy(alpha = 0.6f), fontSize = 12.sp)
            }
        }
    }
}

// Painted mountain sunrise, shown when no photo is added
@Composable
private fun SunriseScene() {
    Canvas(modifier = Modifier.fillMaxSize()) {
        val w = size.width
        val h = size.height
        drawRect(
            Brush.verticalGradient(
                listOf(Color(0xFF1E3A5F), Color(0xFFE88D67), Color(0xFFFFD59E)),
                startY = 0f,
                endY = h * 0.65f
            )
        )
        val sun = Offset(w * 0.62f, h * 0.45f)
        drawCircle(Color(0x44FFF1C1), radius = w * 0.24f, center = sun)
        drawCircle(Color(0xFFFFF1C1), radius = w * 0.12f, center = sun)

        fun ridge(color: Color, vararg points: Pair<Float, Float>) {
            val path = Path().apply {
                moveTo(0f, h)
                points.forEach { lineTo(w * it.first, h * it.second) }
                lineTo(w, h)
                close()
            }
            drawPath(path, color)
        }
        ridge(Color(0xFF5B6C8F), 0f to 0.58f, 0.22f to 0.47f, 0.45f to 0.59f, 0.75f to 0.49f, 1f to 0.57f)
        ridge(Color(0xFF2F5D62), 0f to 0.66f, 0.35f to 0.57f, 0.62f to 0.68f, 0.85f to 0.61f, 1f to 0.65f)
        ridge(Color(0xFF12372A), 0f to 0.74f, 0.28f to 0.70f, 0.55f to 0.77f, 0.8f to 0.71f, 1f to 0.76f)
    }
}
