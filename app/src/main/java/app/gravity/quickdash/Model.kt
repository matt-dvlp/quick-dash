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
)

@Serializable
data class Store(
	val version: Int = 1,
	val groups: List<Group> = emptyList(),
	val tiles: List<Tile> = emptyList(),
	/** manual | opens | name (sorting UI comes in a later slice). */
	val sort: String = "manual",
)
