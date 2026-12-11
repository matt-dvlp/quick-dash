package app.gravity.quickdash

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.systemBarsPadding
import androidx.compose.foundation.text.BasicText
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import app.gravity.quickdash.ui.QdColors
import app.gravity.quickdash.ui.QdFonts

class MainActivity : ComponentActivity() {
	override fun onCreate(savedInstanceState: Bundle?) {
		super.onCreate(savedInstanceState)
		enableEdgeToEdge()
		setContent { Skeleton() }
	}
}

/** Slice 0: proves the build, signing, fonts and palette. Replaced by the real dashboard next. */
@Composable
private fun Skeleton() {
	Column(
		modifier = Modifier
			.fillMaxSize()
			.background(QdColors.Bg)
			.systemBarsPadding()
			.padding(24.dp),
		verticalArrangement = Arrangement.Center,
	) {
		BasicText(
			text = "quick-dash_",
			style = TextStyle(
				fontFamily = QdFonts.Mono,
				fontWeight = FontWeight.SemiBold,
				fontSize = 32.sp,
				color = QdColors.Text,
			),
		)
		BasicText(
			text = "build ${BuildConfig.GIT_SHA} · ${BuildConfig.BUILD_TIME}",
			modifier = Modifier.padding(top = 12.dp),
			style = TextStyle(
				fontFamily = QdFonts.Mono,
				fontSize = 12.sp,
				color = QdColors.Muted,
			),
		)
		BasicText(
			text = "skeleton",
			modifier = Modifier
				.padding(top = 24.dp)
				.background(SolidColor(QdColors.Accent))
				.padding(horizontal = 14.dp, vertical = 10.dp),
			style = TextStyle(
				fontFamily = QdFonts.Grotesk,
				fontWeight = FontWeight.Bold,
				fontSize = 16.sp,
				color = QdColors.OnAccent,
			),
		)
	}
}
