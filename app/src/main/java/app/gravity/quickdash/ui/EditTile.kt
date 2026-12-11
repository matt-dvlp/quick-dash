package app.gravity.quickdash.ui

import android.graphics.Bitmap
import android.widget.Toast
import androidx.activity.compose.BackHandler
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.BasicText
import androidx.compose.foundation.verticalScroll
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import app.gravity.quickdash.Group
import app.gravity.quickdash.IconRenderer
import app.gravity.quickdash.IconStore
import app.gravity.quickdash.LinkFetch
import app.gravity.quickdash.Rendered
import app.gravity.quickdash.Tile
import app.gravity.quickdash.TileSize
import app.gravity.quickdash.renderPackage
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

/** How the tile's icon changes on save. */
enum class IconChange { KEEP, NEW, LETTER }

/** Full-screen edit page for one tile: name, address, group, open-with, icon, remove. */
@OptIn(androidx.compose.foundation.layout.ExperimentalLayoutApi::class)
@Composable
fun EditTileScreen(
	tile: Tile,
	groups: List<Group>,
	onCancel: () -> Unit,
	onRemove: () -> Unit,
	onSave: (Tile, IconChange, Rendered?) -> Unit,
) {
	val ctx = LocalContext.current
	val scope = rememberCoroutineScope()
	var name by remember { mutableStateOf(tile.title) }
	var url by remember { mutableStateOf(tile.url ?: "") }
	var groupId by remember { mutableStateOf(tile.groupId) }
	var openWith by remember { mutableStateOf(tile.openWith) }
	var tileSize by remember { mutableStateOf(if (TileSize.valid(tile.w, tile.h)) tile.w to tile.h else 1 to 1) }
	var change by remember { mutableStateOf(IconChange.KEEP) }
	var fresh by remember { mutableStateOf<Rendered?>(null) }
	var busy by remember { mutableStateOf(false) }
	BackHandler(onBack = onCancel)

	val current by produceState<ImageBitmap?>(null, tile.id) {
		value = if (tile.hasIcon) withContext(Dispatchers.IO) { IconStore.load(ctx, tile.id)?.asImageBitmap() } else null
	}
	val preview: ImageBitmap? = when (change) {
		IconChange.KEEP -> current
		IconChange.NEW -> fresh?.bitmap?.asImageBitmap()
		IconChange.LETTER -> null
	}
	val previewColor = when (change) {
		IconChange.KEEP -> tile.color?.let { Color(it) }
		IconChange.NEW -> fresh?.color?.let { Color(it) }
		IconChange.LETTER -> null
	}
	val isLink = tile.pkg == null
	val normUrl = if (isLink) LinkFetch.normalise(url) else null
	val valid = name.isNotBlank() && (!isLink || normUrl != null)

	Column(Modifier.fillMaxSize().background(QdColors.Bg).imePadding()) {
		Column(
			Modifier
				.weight(1f)
				.statusBarsPadding()
				.verticalScroll(rememberScrollState())
				.padding(horizontal = 16.dp),
		) {
			BasicText(
				"EDIT_",
				modifier = Modifier.padding(top = 14.dp, bottom = 18.dp),
				style = TextStyle(fontFamily = QdFonts.Mono, fontWeight = FontWeight.SemiBold, fontSize = 30.sp, letterSpacing = (-1.2).sp, color = QdColors.Text),
			)
			Row(horizontalArrangement = Arrangement.spacedBy(16.dp)) {
				Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(14.dp)) {
					FieldLabel("NAME")
					QdField(name, { name = it }, "name", KeyboardType.Text)
					if (isLink) {
						FieldLabel("URL")
						QdField(url, { url = it }, "example.com", KeyboardType.Uri)
					} else {
						FieldLabel("APP")
						BasicText(tile.pkg ?: "", maxLines = 2, style = TextStyle(fontFamily = QdFonts.Mono, fontSize = 11.sp, color = QdColors.Muted))
					}
				}
				Box(Modifier.size(112.dp).border(1.dp, QdColors.Line)) {
					TileFace(name.ifBlank { "?" }, previewColor, preview, Modifier.fillMaxSize())
					if (busy) {
						Box(Modifier.fillMaxSize().background(Color(0x66000000)), contentAlignment = Alignment.Center) {
							BasicText("…", style = TextStyle(fontFamily = QdFonts.Mono, fontSize = 20.sp, color = Color.White))
						}
					}
				}
			}

			Section("ICON")
			FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
				Chip(if (isLink) "REFETCH FROM SITE" else "REFRESH FROM APP", false) {
					if (busy) return@Chip
					scope.launch {
						busy = true
						val r: Rendered? = if (isLink) {
							val n = normUrl
							if (n == null) null else LinkFetch.fetch(n).icon?.let { b: Bitmap ->
								withContext(Dispatchers.Default) { IconRenderer.renderLogo(b) }
							}
						} else {
							withContext(Dispatchers.Default) { renderPackage(ctx, tile.pkg!!) }
						}
						busy = false
						if (r == null) {
							Toast.makeText(ctx, "No icon found", Toast.LENGTH_SHORT).show()
						} else {
							fresh = r
							change = IconChange.NEW
						}
					}
				}
				Chip("LETTER TILE", change == IconChange.LETTER) { change = IconChange.LETTER }
				if (change != IconChange.KEEP) Chip("UNDO", false) { change = IconChange.KEEP }
			}

			Section("SIZE")
			Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
				TileSize.all.forEach { sz -> SizeChip(sz.first, sz.second, sz == tileSize) { tileSize = sz } }
			}

			if (groups.size > 1) {
				Section("GROUP")
				FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
					groups.forEach { g -> Chip(g.name.uppercase(), g.id == groupId) { groupId = g.id } }
				}
			}

			if (isLink) {
				Section("OPEN WITH")
				Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
					Chip("AUTO", openWith == "auto") { openWith = "auto" }
					Chip("BROWSER", openWith == "browser") { openWith = "browser" }
				}
				BasicText(
					if (openWith == "auto") "Opens in the app that handles this site, if you have one; otherwise the browser." else "Always opens in the browser.",
					modifier = Modifier.padding(top = 8.dp),
					style = TextStyle(fontFamily = QdFonts.Mono, fontSize = 11.sp, color = QdColors.Muted),
				)
			}

			BasicText(
				"REMOVE THIS TILE",
				modifier = Modifier
					.padding(top = 28.dp, bottom = 24.dp)
					.clickable(onClick = onRemove)
					.padding(vertical = 8.dp),
				style = TextStyle(fontFamily = QdFonts.Mono, fontWeight = FontWeight.SemiBold, fontSize = 12.sp, letterSpacing = 1.sp, color = QdColors.Accent),
			)
		}
		Column(Modifier.fillMaxWidth().background(QdColors.Surface).navigationBarsPadding()) {
			Box(Modifier.fillMaxWidth().height(1.dp).background(QdColors.Line))
			Row(Modifier.fillMaxWidth().height(66.dp)) {
				BarButton("CANCEL", 1f, QdColors.Surface, QdColors.Text, true, onCancel)
				BarButton("SAVE", 1.3f, if (valid) QdColors.Accent else QdColors.Surface2, if (valid) QdColors.OnAccent else QdColors.Muted, valid) {
					onSave(
						tile.copy(title = name.trim(), url = if (isLink) normUrl else null, groupId = groupId, openWith = openWith, w = tileSize.first, h = tileSize.second),
						change,
						fresh,
					)
				}
			}
		}
	}
}

/** Size choice: a little drawing of the footprint (3 columns wide, 2 rows) plus its label. */
@Composable
private fun SizeChip(w: Int, h: Int, on: Boolean, onClick: () -> Unit) {
	val fg = if (on) QdColors.OnAccent else QdColors.Text
	Column(
		Modifier
			.background(if (on) QdColors.Accent else QdColors.Surface2)
			.border(1.dp, if (on) QdColors.Accent else QdColors.Line)
			.clickable(onClick = onClick)
			.padding(horizontal = 10.dp, vertical = 8.dp),
		horizontalAlignment = Alignment.CenterHorizontally,
		verticalArrangement = Arrangement.spacedBy(6.dp),
	) {
		Canvas(Modifier.size(width = 36.dp, height = 24.dp)) {
			val cell = size.width / 3f
			drawRect(fg.copy(alpha = 0.25f), topLeft = Offset.Zero, size = Size(size.width, cell * 2f), style = Stroke(1.dp.toPx()))
			drawRect(fg, topLeft = Offset.Zero, size = Size(cell * w, cell * h))
		}
		BasicText(
			"$w×$h",
			style = TextStyle(fontFamily = QdFonts.Mono, fontWeight = FontWeight.SemiBold, fontSize = 11.5.sp, color = fg),
		)
	}
}

@Composable
private fun Section(label: String) {
	Box(Modifier.padding(top = 24.dp, bottom = 10.dp)) { FieldLabel(label) }
}
