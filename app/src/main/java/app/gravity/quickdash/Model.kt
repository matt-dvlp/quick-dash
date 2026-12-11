package app.gravity.quickdash

import kotlinx.serialization.Serializable
import java.util.UUID

fun newId(): String = UUID.randomUUID().toString().take(8)

@Serializable
data class Group(
	val id: String = newId(),
	val name: String,
)

@Serializable
data class Tile(
	val id: String = newId(),
	val title: String,
	/** Web link to open. Null for an installed-app tile. */
	val url: String? = null,
	/** Package name of an installed app (used by the app picker, later slice). */
	val pkg: String? = null,
	val groupId: String,
	val opens: Int = 0,
	/** True when icons/<id>.png exists (rendered flush tile image). */
	val hasIcon: Boolean = false,
	/** auto = installed handler app if any, else browser; browser = always the browser. */
	val openWith: String = "auto",
	/** Fallback tile colour (ARGB) when no icon image is cached. */
	val color: Int? = null,
	/** Size in grid cells. Only 1x1, 2x1, 3x1 and 2x2 are valid (see [TileSize]); anything else counts as 1x1. */
	val w: Int = 1,
	val h: Int = 1,
)

/** The four tile sizes: normal, wide, full row, big square. */
object TileSize {
	val all = listOf(1 to 1, 2 to 1, 3 to 1, 2 to 2)
	fun valid(w: Int, h: Int) = (w to h) in all
}

val Tile.spanW: Int get() = if (TileSize.valid(w, h)) w else 1
val Tile.spanH: Int get() = if (TileSize.valid(w, h)) h else 1

@Serializable
data class Store(
	val version: Int = 1,
	val groups: List<Group> = emptyList(),
	val tiles: List<Tile> = emptyList(),
	/** manual | opens | name (sorting UI comes in a later slice). */
	val sort: String = "manual",
)
