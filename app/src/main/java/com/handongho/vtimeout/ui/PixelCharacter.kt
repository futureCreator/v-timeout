package com.handongho.vtimeout.ui

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.size
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp
import com.handongho.vtimeout.ui.theme.*

enum class CharacterState { COMFORTABLE, CAUTION, URGENT }

fun stateFromDaysLeft(daysLeft: Long): CharacterState = when {
    daysLeft > 60 -> CharacterState.COMFORTABLE
    daysLeft > 14 -> CharacterState.CAUTION
    else -> CharacterState.URGENT
}

@Composable
fun PixelCharacter(
    state: CharacterState,
    modifier: Modifier = Modifier
) {
    val outfitColor = when (state) {
        CharacterState.COMFORTABLE -> ComfortableStart
        CharacterState.CAUTION -> CautionStart
        CharacterState.URGENT -> UrgentStart
    }
    val shoeColor = when (state) {
        CharacterState.COMFORTABLE -> ShoeColorComfortable
        CharacterState.CAUTION -> ShoeColorCaution
        CharacterState.URGENT -> ShoeColorUrgent
    }

    Canvas(modifier = modifier.size(28.dp, 36.dp)) {
        val px = size.width / 14f
        val py = size.height / 16f

        fun rect(col: Int, row: Int, w: Int, h: Int, color: Color) {
            drawRect(color, Offset(col * px, row * py), Size(w * px, h * py))
        }

        // Hair
        rect(4, 0, 6, 1, HairColor)
        rect(3, 1, 8, 1, HairColor)

        // Head
        rect(4, 2, 6, 3, SkinColor)
        // Eyes
        rect(6, 3, 2, 1, Color(0xFF333333))
        // Cheeks
        rect(4, 3, 1, 1, CheekColor.copy(alpha = 0.6f))
        rect(9, 3, 1, 1, CheekColor.copy(alpha = 0.6f))
        // Mouth
        rect(5, 4, 4, 1, CheekColor)

        // Body
        rect(3, 5, 8, 4, outfitColor)
        // Collar detail
        rect(5, 5, 4, 1, outfitColor.copy(alpha = 0.7f))

        // Arms (running pose varies by state)
        when (state) {
            CharacterState.COMFORTABLE -> {
                rect(0, 6, 3, 2, SkinColor)
                rect(11, 5, 3, 2, SkinColor)
            }
            CharacterState.CAUTION -> {
                rect(0, 5, 3, 2, SkinColor)
                rect(11, 6, 3, 2, SkinColor)
            }
            CharacterState.URGENT -> {
                rect(0, 4, 3, 2, SkinColor)
                rect(11, 6, 3, 2, SkinColor)
            }
        }

        // Pants
        rect(3, 9, 3, 4, PantsColor)
        rect(8, 9, 3, 3, PantsColor)

        // Shoes (pose varies)
        when (state) {
            CharacterState.COMFORTABLE -> {
                rect(2, 13, 4, 2, shoeColor)
                rect(9, 12, 4, 2, shoeColor)
            }
            CharacterState.CAUTION -> {
                rect(1, 13, 5, 2, shoeColor)
                rect(9, 11, 4, 2, shoeColor)
            }
            CharacterState.URGENT -> {
                rect(0, 13, 5, 2, shoeColor)
                rect(10, 11, 4, 2, shoeColor)
            }
        }

        // Sweat drops (urgent only)
        if (state == CharacterState.URGENT) {
            rect(11, 1, 2, 1, SweatColor)
            rect(12, 2, 1, 2, SweatColor)
        }
    }
}

@Composable
fun DustParticles(
    state: CharacterState,
    modifier: Modifier = Modifier
) {
    val count = when (state) {
        CharacterState.COMFORTABLE -> 2
        CharacterState.CAUTION -> 3
        CharacterState.URGENT -> 3
    }
    Canvas(modifier = modifier.size(16.dp, 12.dp)) {
        val px = size.width / 8f
        val positions = listOf(0 to 3, 2 to 1, 4 to 4)
        positions.take(count).forEachIndexed { i, (x, y) ->
            val alpha = 0.3f - i * 0.08f
            drawRect(
                DustColor.copy(alpha = alpha),
                Offset(x * px, y * px),
                Size(2 * px, 2 * px)
            )
        }
    }
}
