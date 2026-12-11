package app.gravity.quickdash.ui

import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectDragGesturesAfterLongPress
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.text.BasicText
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableIntStateOf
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
import androidx.compose.ui.graphics.asAndroidBitmap
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.layout.Layout
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Constraints
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.zIndex
import app.gravity.quickdash.IconStore
import app.gravity.quickdash.Tile
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

/**
 * Flush 3-column grid of tiles (1x1, 2x1, 3x1 or 2x2 cells), packed first-fit into bands that
 * are lazily composed. In edit mode: tap = edit page, ✕ = remove, long-press + drag = reorder.
 * [useSizes] false draws every tile as 1x1 (search results).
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
	useSizes: Boolean = true,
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
	val listState = rememberLazyListState()
	// Local order while dragging; reset whenever the stored order changes.
	var order by remember(tiles) { mutableStateOf(tiles) }
	var dragKey by remember { mutableStateOf<String?>(null) }
	var dragDelta by remember { mutableStateOf(Offset.Zero) }
	var widthPx by remember { mutableIntStateOf(0) }
	val commit by rememberUpdatedState(onReorder)
	val placed = remember(order, useSizes) { packTiles(order, useSizes) }
	val bands = remember(placed) { bandsOf(placed) }
	val placedNow by rememberUpdatedState(placed)
	val bandsNow by rememberUpdatedState(bands)
	val orderNow by rememberUpdatedState(order)

	val dragModifier = if (!editing) Modifier else Modifier.pointerInput(useSizes) {
		// After a swap the dragged tile may sit under the tile it displaced; don't swap straight back.
		var blocked: String? = null
		fun cell() = widthPx / GRID_COLS.toFloat()
		fun scrollY(): Float {
			val b = bandsNow.getOrNull(listState.firstVisibleItemIndex)
			return (b?.top ?: 0) * cell() + listState.firstVisibleItemScrollOffset
		}
		fun inside(p: Placed, x: Float, y: Float): Boolean {
			val c = cell()
			return x >= p.col * c && x < (p.col + p.w) * c && y >= p.row * c && y < (p.row + p.h) * c
		}
		detectDragGesturesAfterLongPress(
			onDragStart = { pos ->
				val y = pos.y + scrollY()
				dragKey = placedNow.firstOrNull { inside(it, pos.x, y) }?.tile?.id
				dragDelta = Offset.Zero
				blocked = null
			},
			onDrag = { change, amount ->
				change.consume()
				val key = dragKey ?: return@detectDragGesturesAfterLongPress
				dragDelta += amount
				val c = cell()
				val cur = placedNow.firstOrNull { it.tile.id == key } ?: return@detectDragGesturesAfterLongPress
				val cx = (cur.col + cur.w / 2f) * c + dragDelta.x
				val cy = (cur.row + cur.h / 2f) * c + dragDelta.y
				blocked?.let { id ->
					val b = placedNow.firstOrNull { it.tile.id == id }
					if (b == null || !inside(b, cx, cy)) blocked = null
				}
				val target = placedNow.firstOrNull { it.tile.id != key && it.tile.id != blocked && inside(it, cx, cy) }
					?: return@detectDragGesturesAfterLongPress
				val from = orderNow.indexOfFirst { it.id == key }
				val to = orderNow.indexOfFirst { it.id == target.tile.id }
				if (from < 0 || to < 0) return@detectDragGesturesAfterLongPress
				val l = orderNow.toMutableList()
				l.add(to, l.removeAt(from))
				order = l
				blocked = target.tile.id
				// Keep the tile under the finger: the layout just moved it, so shift the drag offset back.
				val after = packTiles(l, useSizes).first { it.tile.id == key }
				dragDelta -= Offset((after.col - cur.col) * c, (after.row - cur.row) * c)
			},
			onDragEnd = {
				dragKey = null
				dragDelta = Offset.Zero
				commit(orderNow.map { it.id })
			},
			onDragCancel = {
				dragKey = null
				dragDelta = Offset.Zero
				commit(orderNow.map { it.id })
			},
		)
	}

	LazyColumn(
		modifier.fillMaxSize().onSizeChanged { widthPx = it.width }.then(dragModifier),
		state = listState,
	) {
		items(bands, key = { it.top }) { band ->
			val hasDrag = band.items.any { it.tile.id == dragKey }
			BandLayout(band, Modifier.fillMaxWidth().zIndex(if (hasDrag) 1f else 0f)) {
				for (p in band.items) key(p.tile.id) {
					val dragging = p.tile.id == dragKey
					TileCell(
						tile = p.tile,
						cw = p.w,
						ch = p.h,
						editing = editing,
						showOpens = showOpens,
						dragging = dragging,
						delta = if (dragging) dragDelta else Offset.Zero,
						onClick = { if (editing) onEdit(p.tile) else onOpen(p.tile) },
						onRemove = { onRemove(p.tile) },
					)
				}
			}
		}
	}
}

/** Places each tile of a band at its column/row; the cell is a third of the width, flush, no gaps. */
@Composable
private fun BandLayout(band: Band, modifier: Modifier, content: @Composable () -> Unit) {
	Layout(content, modifier) { measurables, c ->
		val w = c.maxWidth
		val cell = w / GRID_COLS
		val boxes = band.items.mapIndexed { i, p ->
			val x0 = p.col * w / GRID_COLS
			val x1 = (p.col + p.w) * w / GRID_COLS
			Triple(measurables[i].measure(Constraints.fixed(x1 - x0, p.h * cell)), x0, (p.row - band.top) * cell)
		}
		layout(w, band.rows * cell) { boxes.forEach { (pl, x, y) -> pl.place(x, y) } }
	}
}

private val letterColors = listOf(
	0xFFF25C2A, 0xFF2F81F7, 0xFF1DB954, 0xFFFFCB2F,
	0xFF8B5CF6, 0xFF14B8A6, 0xFFEC4899, 0xFFDC2626,
).map { Color(it) }

/** Stable colour for a title when the tile has no stored one. */
fun letterColor(title: String): Color = letterColors[(title.hashCode() and 0x7fffffff) % letterColors.size]

@Composable
private fun TileCell(
	tile: Tile,
	cw: Int,
	ch: Int,
	editing: Boolean,
	showOpens: Boolean,
	dragging: Boolean,
	delta: Offset,
	onClick: () -> Unit,
	onRemove: () -> Unit,
) {
	val ctx = LocalContext.current
	val bmp by produceState<ImageBitmap?>(
		if (tile.hasIcon) IconStore.peek(tile.id)?.asImageBitmap() else null,
		tile.id, tile.hasIcon, tile.color,
	) {
		value = if (tile.hasIcon) withContext(Dispatchers.IO) { IconStore.load(ctx, tile.id)?.asImageBitmap() } else null
	}
	// Wide tiles show the square icon centred on its own edge colour, so nothing is cropped.
	val edge = remember(bmp, cw, ch) { if (cw != ch) bmp?.let { edgeColor(it) } else null }
	val base = Modifier.fillMaxSize()
	val mod = if (dragging) {
		base.zIndex(1f).graphicsLayer {
			translationX = delta.x
			translationY = delta.y
			scaleX = 1.04f
			scaleY = 1.04f
			alpha = 0.92f
		}
	} else base
	Box(mod.clickable(onClick = onClick)) {
		TileFace(
			title = tile.title,
			color = edge ?: tile.color?.let { Color(it) },
			image = bmp,
			modifier = Modifier.fillMaxSize(),
			big = cw > 1 || ch > 1,
			fit = cw != ch,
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

/** Average colour of the icon's outer ring (sampled), used to extend the icon sideways on wide tiles. */
private fun edgeColor(img: ImageBitmap): Color {
	val b = img.asAndroidBitmap()
	val w = b.width
	val h = b.height
	var r = 0L; var g = 0L; var bl = 0L; var n = 0
	fun add(px: Int) { r += (px shr 16) and 0xFF; g += (px shr 8) and 0xFF; bl += px and 0xFF; n++ }
	val sx = maxOf(1, w / 24)
	val sy = maxOf(1, h / 24)
	for (x in 0 until w step sx) { add(b.getPixel(x, 0)); add(b.getPixel(x, h - 1)) }
	for (y in 0 until h step sy) { add(b.getPixel(0, y)); add(b.getPixel(w - 1, y)) }
	return Color(0xFF000000.toInt() or ((r / n).toInt() shl 16) or ((g / n).toInt() shl 8) or (bl / n).toInt())
}

/** One flush tile: icon image (or coloured letter) filling the cell, name bottom-left. */
@Composable
fun TileFace(
	title: String,
	color: Color?,
	image: ImageBitmap?,
	modifier: Modifier = Modifier,
	/** Larger title, for tiles bigger than 1x1. */
	big: Boolean = false,
	/** Fit the icon inside instead of cropping it (non-square tiles). */
	fit: Boolean = false,
) {
	val bg = color ?: letterColor(title)
	val fg = if (bg.luminance() > 0.55f) Color(0xFF1A0D08) else Color.White
	Box(modifier.background(bg)) {
		if (image != null) {
			Image(image, contentDescription = null, modifier = Modifier.fillMaxSize(), contentScale = if (fit) ContentScale.Fit else ContentScale.Crop)
		} else {
			BasicText(
				title.trim().take(1).uppercase(),
				modifier = Modifier.align(Alignment.Center).padding(bottom = 14.dp),
				style = TextStyle(
					fontFamily = QdFonts.Grotesk,
					fontWeight = FontWeight.Bold,
					fontSize = if (big) 56.sp else 42.sp,
					color = fg,
				),
			)
		}
		Box(
			Modifier
				.align(Alignment.BottomStart)
				.fillMaxWidth()
				.height(if (big) 38.dp else 30.dp)
				.background(Brush.verticalGradient(listOf(Color.Transparent, Color(0x99000000)))),
		)
		BasicText(
			title,
			modifier = Modifier.align(Alignment.BottomStart).padding(start = if (big) 10.dp else 7.dp, end = 7.dp, bottom = if (big) 9.dp else 6.dp),
			maxLines = 1,
			overflow = TextOverflow.Ellipsis,
			style = TextStyle(
				fontFamily = QdFonts.Mono,
				fontSize = if (big) 13.sp else 10.5.sp,
				color = Color.White,
			),
		)
	}
}
