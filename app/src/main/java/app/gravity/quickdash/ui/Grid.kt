package app.gravity.quickdash.ui

import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectDragGesturesAfterLongPress
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyGridItemScope
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.lazy.grid.rememberLazyGridState
import androidx.compose.foundation.text.BasicText
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.zIndex
import app.gravity.quickdash.IconStore
import app.gravity.quickdash.Tile
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

/**
 * Flush 3-column grid: no gaps, every cell is a square filled with the icon background.
 * In edit mode: tap = edit page, ✕ = remove, long-press + drag = reorder.
 */
@Composable
fun TileGrid(
	tiles: List<Tile>,
	editing: Boolean,
	onOpen: (Tile) -> Unit,
	onEdit: (Tile) -> Unit,
	onRemove: (Tile) -> Unit,
	onReorder: (List<String>) -> Unit,
	modifier: Modifier = Modifier,
	showOpens: Boolean = false,
	emptyText: String = "NO LINKS YET\nTAP ADD",
) {
	if (tiles.isEmpty()) {
		Box(modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
			BasicText(
				emptyText,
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
	val gridState = rememberLazyGridState()
	// Local order while dragging; reset whenever the stored order changes.
	var order by remember(tiles) { mutableStateOf(tiles) }
	var dragKey by remember { mutableStateOf<String?>(null) }
	var dragDelta by remember { mutableStateOf(Offset.Zero) }
	val commit by rememberUpdatedState(onReorder)

	val dragModifier = if (!editing) Modifier else Modifier.pointerInput(Unit) {
		detectDragGesturesAfterLongPress(
			onDragStart = { pos ->
				val hit = gridState.layoutInfo.visibleItemsInfo.firstOrNull {
					pos.x >= it.offset.x && pos.x < it.offset.x + it.size.width &&
						pos.y >= it.offset.y && pos.y < it.offset.y + it.size.height
				}
				dragKey = hit?.key as? String
				dragDelta = Offset.Zero
			},
			onDrag = { change, amount ->
				change.consume()
				val key = dragKey ?: return@detectDragGesturesAfterLongPress
				dragDelta += amount
				val info = gridState.layoutInfo.visibleItemsInfo
				val cur = info.firstOrNull { it.key == key } ?: return@detectDragGesturesAfterLongPress
				val from = order.indexOfFirst { it.id == key }
				// Layout not yet updated after our last swap: wait for the next frame.
				if (from < 0 || cur.index != from) return@detectDragGesturesAfterLongPress
				val cx = cur.offset.x + cur.size.width / 2f + dragDelta.x
				val cy = cur.offset.y + cur.size.height / 2f + dragDelta.y
				val target = info.firstOrNull {
					it.key != key && cx >= it.offset.x && cx < it.offset.x + it.size.width &&
						cy >= it.offset.y && cy < it.offset.y + it.size.height
				} ?: return@detectDragGesturesAfterLongPress
				val to = order.indexOfFirst { it.id == target.key }
				if (to < 0) return@detectDragGesturesAfterLongPress
				val l = order.toMutableList()
				l.add(to, l.removeAt(from))
				order = l
				dragDelta -= Offset((target.offset.x - cur.offset.x).toFloat(), (target.offset.y - cur.offset.y).toFloat())
			},
			onDragEnd = {
				dragKey = null
				dragDelta = Offset.Zero
				commit(order.map { it.id })
			},
			onDragCancel = {
				dragKey = null
				dragDelta = Offset.Zero
				commit(order.map { it.id })
			},
		)
	}

	LazyVerticalGrid(GridCells.Fixed(3), modifier.fillMaxSize().then(dragModifier), state = gridState) {
		items(order, key = { it.id }) { t ->
			val dragging = t.id == dragKey
			TileCell(
				tile = t,
				editing = editing,
				showOpens = showOpens,
				dragging = dragging,
				delta = if (dragging) dragDelta else Offset.Zero,
				onClick = { if (editing) onEdit(t) else onOpen(t) },
				onRemove = { onRemove(t) },
			)
		}
	}
}

private val letterColors = listOf(
	0xFFF25C2A, 0xFF2F81F7, 0xFF1DB954, 0xFFFFCB2F,
	0xFF8B5CF6, 0xFF14B8A6, 0xFFEC4899, 0xFFDC2626,
).map { Color(it) }

/** Stable colour for a title when the tile has no stored one. */
fun letterColor(title: String): Color = letterColors[(title.hashCode() and 0x7fffffff) % letterColors.size]

@Composable
private fun LazyGridItemScope.TileCell(
	tile: Tile,
	editing: Boolean,
	showOpens: Boolean,
	dragging: Boolean,
	delta: Offset,
	onClick: () -> Unit,
	onRemove: () -> Unit,
) {
	val ctx = LocalContext.current
	val bmp by produceState<ImageBitmap?>(null, tile.id, tile.hasIcon, tile.color) {
		value = if (tile.hasIcon) withContext(Dispatchers.IO) { IconStore.load(ctx, tile.id)?.asImageBitmap() } else null
	}
	val base = Modifier.fillMaxWidth().aspectRatio(1f)
	val mod = if (dragging) {
		base.zIndex(1f).graphicsLayer {
			translationX = delta.x
			translationY = delta.y
			scaleX = 1.06f
			scaleY = 1.06f
			alpha = 0.92f
		}
	} else base.animateItem()
	Box(mod.clickable(onClick = onClick)) {
		TileFace(
			title = tile.title,
			color = tile.color?.let { Color(it) },
			image = bmp,
			modifier = Modifier.fillMaxSize(),
		)
		if (showOpens && !editing && tile.opens > 0) {
			BasicText(
				tile.opens.toString(),
				modifier = Modifier.align(Alignment.TopStart).background(Color(0xCC1F0609)).padding(horizontal = 6.dp, vertical = 3.dp),
				style = TextStyle(fontFamily = QdFonts.Mono, fontWeight = FontWeight.SemiBold, fontSize = 10.sp, color = QdColors.Accent),
			)
		}
		if (editing) {
			Box(Modifier.fillMaxSize().background(Color(0x33000000)))
			Box(
				Modifier
					.align(Alignment.TopEnd)
					.size(32.dp)
					.background(Color(0xCC1F0609))
					.clickable(onClick = onRemove),
				contentAlignment = Alignment.Center,
			) {
				BasicText("✕", style = TextStyle(fontFamily = QdFonts.Mono, fontWeight = FontWeight.SemiBold, fontSize = 14.sp, color = QdColors.Accent))
			}
		}
	}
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
