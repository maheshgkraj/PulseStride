package com.maheshgkraj.pulsestride.data

import androidx.compose.ui.graphics.Color
import kotlin.random.Random

data class MotivationCardData(
    val quote: String,
    val author: String,
    val topColor: Color,
    val bottomColor: Color,
    val accentColor: Color,
    val sceneType: Int // 0=Sunrise Trail, 1=Mountain Peak, 2=Coastal Horizon, 3=Forest Mist, 4=Starry Run
)

object MotivationBank {
    private val cards = listOf(
        MotivationCardData(
            quote = "A thousand-mile journey begins with a single step.",
            author = "Lao Tzu",
            topColor = Color(0xFF0F172A),
            bottomColor = Color(0xFF065F46),
            accentColor = Color(0xFF34D399),
            sceneType = 0
        ),
        MotivationCardData(
            quote = "Walking is man's best medicine.",
            author = "Hippocrates",
            topColor = Color(0xFF1E1B4B),
            bottomColor = Color(0xFF0284C7),
            accentColor = Color(0xFF38BDF8),
            sceneType = 1
        ),
        MotivationCardData(
            quote = "Every step forward is a step away from yesterday's limits.",
            author = "PulseStride Daily",
            topColor = Color(0xFF451A03),
            bottomColor = Color(0xFFD97706),
            accentColor = Color(0xFFFBBF24),
            sceneType = 2
        ),
        MotivationCardData(
            quote = "Consistency beats intensity every single time.",
            author = "Daily Habit",
            topColor = Color(0xFF064E3B),
            bottomColor = Color(0xFF0F766E),
            accentColor = Color(0xFF2DD4BF),
            sceneType = 3
        ),
        MotivationCardData(
            quote = "Your future self will thank you for today's walk.",
            author = "Keep Moving",
            topColor = Color(0xFF312E81),
            bottomColor = Color(0xFF701A75),
            accentColor = Color(0xFFE879F9),
            sceneType = 4
        ),
        MotivationCardData(
            quote = "Small daily steps compound into extraordinary distance.",
            author = "Milestone Mindset",
            topColor = Color(0xFF0C4A6E),
            bottomColor = Color(0xFF155E75),
            accentColor = Color(0xFF22D3EE),
            sceneType = 0
        ),
        MotivationCardData(
            quote = "Don't break the chain. Ten minutes outside changes everything.",
            author = "Streak Fuel",
            topColor = Color(0xFF7C2D12),
            bottomColor = Color(0xFFBE123C),
            accentColor = Color(0xFFFB7185),
            sceneType = 1
        ),
        MotivationCardData(
            quote = "Energy grows when you move. Start slow, finish proud.",
            author = "Evening Stroll",
            topColor = Color(0xFF172554),
            bottomColor = Color(0xFF1D4ED8),
            accentColor = Color(0xFF60A5FA),
            sceneType = 2
        )
    )

    fun pickRandomCard(): MotivationCardData {
        return cards[Random.nextInt(cards.size)]
    }
}
