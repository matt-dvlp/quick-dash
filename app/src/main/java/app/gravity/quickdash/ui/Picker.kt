package app.gravity.quickdash.ui

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.text.BasicText
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import app.gravity.quickdash.AppEntry
import app.gravity.quickdash.PickerIcons
import app.gravity.quickdash.scanApps
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

/** Full-screen multi-select of installed apps (tab 1) and Chrome web apps (tab 2). */
@Composable
fun AppPicker(
	existing: Set<String>,
	groupName: String,
	onCancel: () -> Unit,
	onConfirm: (List<AppEntry>) -> Unit,
) {
	val ctx = LocalContext.current
	val apps by produceState<List<AppEntry>?>(null) { value = withContext(Dispatchers.Default) { scanApps(ctx) } }
	var tab by remember { mutableIntStateOf(0) }
	var query by remember { mutableStateOf("") }
	var selected by remember { mutableStateOf(setOf<String>()) }
	BackHandler(onBack = onCancel)

	val all = apps
	val normal = all?.filter { !it.web }.orEmpty()
	val web = all?.filter { it.web }.orEmpty()
	val q = query.trim()
	val shown = (if (tab == 0) normal else web).filter { q.isEmpty() || it.label.contains(q, ignoreCase = true) }

	Column(Modifier.fillMaxSize().background(QdColors.Bg).imePadding()) {
		Column(Modifier.statusBarsPadding().padding(horizontal = 16.dp)) {
			BasicText(
				"APPS_",
				modifier = Modifier.padding(top = 14.dp, bottom = 4.dp),
				style = TextStyle(fontFamily = QdFonts.Mono, fontWeight = FontWeight.SemiBold, fontSize = 30.sp, letterSpacing = (-1.2).sp, color = QdColors.Text),
			)
			BasicText(
				"INTO ${groupName.uppercase()}",
				modifier = Modifier.padding(bottom = 14.dp),
				style = TextStyle(fontFamily = QdFonts.Mono, fontSize = 11.sp, letterSpacing = 0.5.sp, color = QdColors.Muted),
			)
			Row(Modifier.padding(bottom = 12.dp), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
				Chip("APPS ${normal.size}", tab == 0) { tab = 0 }
				Chip("WEB APPS ${web.size}", tab == 1) { tab = 1 }
			}
			QdField(query, { query = it }, "filter", KeyboardType.Text)
			Box(Modifier.height(12.dp))
		}
		Box(Modifier.weight(1f).fillMaxWidth()) {
			when {
				all == null -> Message("LOADING…")
				shown.isEmpty() -> Message(if (tab == 1 && q.isEmpty()) "NO WEB APPS INSTALLED" else "NOTHING FOUND")
				else -> LazyVerticalGrid(GridCells.Fixed(3), Modifier.fillMaxSize()) {
					items(shown, key = { it.pkg }) { e ->
						AppCell(
							e,
							selected = e.pkg in selected,
							added = e.pkg in existing,
							onToggle = { selected = if (e.pkg in selected) selected - e.pkg else selected + e.pkg },
						)
					}
				}
			}
		}
		Column(Modifier.fillMaxWidth().background(QdColors.Surface).navigationBarsPadding()) {
			Box(Modifier.fillMaxWidth().height(1.dp).background(QdColors.Line))
			Row(Modifier.fillMaxWidth().height(66.dp)) {
				BarButton("CANCEL", 1f, QdColors.Surface, QdColors.Text, true, onCancel)
				val n = selected.size
				BarButton(
					if (n == 0) "SELECT APPS" else "ADD $n",
					1.3f,
					if (n > 0) QdColors.Accent else QdColors.Surface2,
					if (n > 0) QdColors.OnAccent else QdColors.Muted,
					n > 0,
				) { onConfirm(all.orEmpty().filter { it.pkg in selected }) }
			}
		}
	}
}

@Composable
private fun Message(text: String) {
	Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
		BasicText(text, style = TextStyle(fontFamily = QdFonts.Mono, fontWeight = FontWeight.SemiBold, fontSize = 12.sp, letterSpacing = 1.sp, color = QdColors.Muted))
	}
}

@Composable
private fun Chip(label: String, on: Boolean, onClick: () -> Unit) {
	BasicText(
		label,
		modifier = Modifier
			.background(if (on) QdColors.Accent else QdColors.Surface2)
			.border(1.dp, if (on) QdColors.Accent else QdColors.Line)
			.clickable(onClick = onClick)
			.padding(horizontal = 12.dp, vertical = 8.dp),
		style = TextStyle(
			fontFamily = QdFonts.Mono,
			fontWeight = FontWeight.SemiBold,
			fontSize = 11.5.sp,
			letterSpacing = 0.5.sp,
			color = if (on) QdColors.OnAccent else QdColors.Text,
		),
	)
}

@Composable
private fun AppCell(e: AppEntry, selected: Boolean, added: Boolean, onToggle: () -> Unit) {
	val ctx = LocalContext.current
	val bmp by produceState<ImageBitmap?>(null, e.pkg) {
		value = withContext(Dispatchers.Default) { PickerIcons.get(ctx, e).bitmap.asImageBitmap() }
	}
	Box(
		Modifier
			.fillMaxWidth()
			.aspectRatio(1f)
			.background(QdColors.Surface2)
			.clickable(enabled = !added, onClick = onToggle),
	) {
		bmp?.let { Image(it, contentDescription = null, modifier = Modifier.fillMaxSize(), contentScale = ContentScale.Crop) }
		Box(
			Modifier
				.align(Alignment.BottomStart)
				.fillMaxWidth()
				.height(30.dp)
				.background(Brush.verticalGradient(listOf(Color.Transparent, Color(0x99000000)))),
		)
		BasicText(
			e.label,
			modifier = Modifier.align(Alignment.BottomStart).padding(start = 7.dp, end = 7.dp, bottom = 6.dp),
			maxLines = 1,
			overflow = TextOverflow.Ellipsis,
			style = TextStyle(fontFamily = QdFonts.Mono, fontSize = 10.5.sp, color = Color.White),
		)
		if (added) {
			Box(Modifier.fillMaxSize().background(Color(0xB3000000)), contentAlignment = Alignment.Center) {
				BasicText("ADDED", style = TextStyle(fontFamily = QdFonts.Mono, fontWeight = FontWeight.SemiBold, fontSize = 11.sp, letterSpacing = 1.sp, color = QdColors.Text))
			}
		}
		if (selected) {
			Box(Modifier.fillMaxSize().border(3.dp, QdColors.Accent))
			Box(Modifier.align(Alignment.TopEnd).size(24.dp).background(QdColors.Accent), contentAlignment = Alignment.Center) {
				BasicText("✓", style = TextStyle(fontFamily = QdFonts.Mono, fontWeight = FontWeight.SemiBold, fontSize = 15.sp, color = QdColors.OnAccent))
			}
		}
	}
}
