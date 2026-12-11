package app.gravity.quickdash.ui

import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.text.BasicText
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.produceState
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import app.gravity.quickdash.IconStore
import app.gravity.quickdash.Tile
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

/** Flush 3-column grid: no gaps, every cell is a square filled with the icon background. */
@Composable
fun TileGrid(tiles: List<Tile>, onOpen: (Tile) -> Unit, modifier: Modifier = Modifier) {
	if (tiles.isEmpty()) {
		Box(modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
			BasicText(
				"NO LINKS YET\nTAP ADD",
				style = TextStyle(
					fontFamily = QdFonts.Mono,
					fontWeight = FontWeight.SemiBold,
					fontSize = 12.sp,
					letterSpacing = 1.sp,
					color = QdColors.Muted,
				),
			)
		}
		return
	}
	LazyVerticalGrid(GridCells.Fixed(3), modifier.fillMaxSize()) {
		items(tiles, key = { it.id }) { TileCell(it, onOpen) }
	}
}

private val letterColors = listOf(
	0xFFF25C2A, 0xFF2F81F7, 0xFF1DB954, 0xFFFFCB2F,
	0xFF8B5CF6, 0xFF14B8A6, 0xFFEC4899, 0xFFDC2626,
).map { Color(it) }

/** Stable colour for a title when the tile has no stored one. */
fun letterColor(title: String): Color = letterColors[(title.hashCode() and 0x7fffffff) % letterColors.size]

@Composable
private fun TileCell(tile: Tile, onOpen: (Tile) -> Unit) {
	val ctx = LocalContext.current
	val bmp by produceState<ImageBitmap?>(null, tile.id, tile.hasIcon) {
		value = if (tile.hasIcon) withContext(Dispatchers.IO) { IconStore.load(ctx, tile.id)?.asImageBitmap() } else null
	}
	TileFace(
		title = tile.title,
		color = tile.color?.let { Color(it) },
		image = bmp,
		modifier = Modifier.fillMaxWidth().aspectRatio(1f).clickable { onOpen(tile) },
	)
}

/** One flush tile: icon image (or coloured letter) filling the cell, name bottom-left. */
@Composable
fun TileFace(title: String, color: Color?, image: ImageBitmap?, modifier: Modifier = Modifier) {
	val bg = color ?: letterColor(title)
	val fg = if (bg.luminance() > 0.55f) Color(0xFF1A0D08) else Color.White
	Box(modifier.background(bg)) {
		if (image != null) {
			Image(image, contentDescription = null, modifier = Modifier.fillMaxSize(), contentScale = ContentScale.Crop)
		} else {
			BasicText(
				title.trim().take(1).uppercase(),
				modifier = Modifier.align(Alignment.Center).padding(bottom = 14.dp),
				style = TextStyle(
					fontFamily = QdFonts.Grotesk,
					fontWeight = FontWeight.Bold,
					fontSize = 42.sp,
					color = fg,
				),
			)
		}
		Box(
			Modifier
				.align(Alignment.BottomStart)
				.fillMaxWidth()
				.height(30.dp)
				.background(Brush.verticalGradient(listOf(Color.Transparent, Color(0x99000000)))),
		)
		BasicText(
			title,
			modifier = Modifier.align(Alignment.BottomStart).padding(start = 7.dp, end = 7.dp, bottom = 6.dp),
			maxLines = 1,
			overflow = TextOverflow.Ellipsis,
			style = TextStyle(
				fontFamily = QdFonts.Mono,
				fontSize = 10.5.sp,
				color = Color.White,
			),
		)
	}
}
