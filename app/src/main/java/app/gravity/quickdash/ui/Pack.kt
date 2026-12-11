package app.gravity.quickdash.ui

import app.gravity.quickdash.Tile
import app.gravity.quickdash.spanH
import app.gravity.quickdash.spanW

/** A tile placed on the 3-column grid (cell units). */
class Placed(val tile: Tile, val col: Int, val row: Int, val w: Int, val h: Int)

/** Consecutive grid rows that no tile crosses; one lazy-list item, so only visible bands are composed. */
class Band(val top: Int, val rows: Int, val items: List<Placed>)

const val GRID_COLS = 3

/**
 * First-fit packing, like CSS `grid-auto-flow: dense`: every tile (in list order) takes the first
 * free spot reading left to right, top to bottom, so later small tiles back-fill gaps left by wide ones.
 * With [sizes] false every tile counts as 1x1 (search results).
 */
fun packTiles(tiles: List<Tile>, sizes: Boolean): List<Placed> {
	val occ = ArrayList<BooleanArray>()
	fun free(r: Int, c: Int, w: Int, h: Int): Boolean {
		for (y in r until r + h) {
			if (y >= occ.size) break
			for (x in c until c + w) if (occ[y][x]) return false
		}
		return true
	}
	val out = ArrayList<Placed>(tiles.size)
	for (t in tiles) {
		val w = if (sizes) t.spanW else 1
		val h = if (sizes) t.spanH else 1
		var r = 0
		search@ while (true) {
			for (c in 0..GRID_COLS - w) {
				if (!free(r, c, w, h)) continue
				while (occ.size < r + h) occ.add(BooleanArray(GRID_COLS))
				for (y in r until r + h) for (x in c until c + w) occ[y][x] = true
				out.add(Placed(t, c, r, w, h))
				break@search
			}
			r++
		}
	}
	return out
}

fun bandsOf(placed: List<Placed>): List<Band> {
	val rows = placed.maxOfOrNull { it.row + it.h } ?: return emptyList()
	val linked = BooleanArray(rows) // linked[r]: a tile spans rows r and r+1
	for (p in placed) for (r in p.row until p.row + p.h - 1) linked[r] = true
	val out = ArrayList<Band>()
	var start = 0
	for (r in 0 until rows) {
		if (r == rows - 1 || !linked[r]) {
			out.add(Band(start, r - start + 1, placed.filter { it.row in start..r }))
			start = r + 1
		}
	}
	return out
}
