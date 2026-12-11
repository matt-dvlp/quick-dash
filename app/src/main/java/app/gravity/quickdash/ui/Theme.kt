package app.gravity.quickdash.ui

import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.Font
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import app.gravity.quickdash.R

/** Palette 1 "Espresso & Vermilion" (approved design). Tokens only; swap here to re-skin. */
object QdColors {
	val Bg = Color(0xFF170E08)
	val Surface = Color(0xFF271B13)
	val Surface2 = Color(0xFF36261C)
	val Line = Color(0xFF4F3B2E)
	val Text = Color(0xFFF6EEDC)
	val Muted = Color(0xFFBAA88F)
	val Accent = Color(0xFFF77036)
	val OnAccent = Color(0xFF21110A)
}

object QdFonts {
	val Grotesk = FontFamily(
		Font(R.font.space_grotesk_medium, FontWeight.Medium),
		Font(R.font.space_grotesk_bold, FontWeight.Bold),
	)
	val Mono = FontFamily(
		Font(R.font.jetbrains_mono_regular, FontWeight.Normal),
		Font(R.font.jetbrains_mono_semibold, FontWeight.SemiBold),
	)
}
