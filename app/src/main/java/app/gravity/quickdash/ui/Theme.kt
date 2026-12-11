package app.gravity.quickdash.ui

import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.Font
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import app.gravity.quickdash.R

/** Palette 3 "Oxblood & Apricot" (chosen 2026-12-11, dark only). Tokens only; swap here to re-skin. */
object QdColors {
	val Bg = Color(0xFF1F0609)
	val Surface = Color(0xFF340F14)
	val Surface2 = Color(0xFF461920)
	val Line = Color(0xFF662E37)
	val Text = Color(0xFFFEEADB)
	val Muted = Color(0xFFD5A39B)
	val Accent = Color(0xFFFDB862)
	val OnAccent = Color(0xFF290C08)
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
