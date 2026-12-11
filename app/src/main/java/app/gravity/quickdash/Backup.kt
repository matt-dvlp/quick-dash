package app.gravity.quickdash

import android.content.Context
import android.graphics.BitmapFactory
import android.net.Uri
import android.util.Base64
import kotlinx.serialization.Serializable
import kotlinx.serialization.json.Json
import java.io.File

/** One-file backup: the whole store plus every tile image (base64 PNG). */
@Serializable
class Backup(
	val format: String = FORMAT,
	val version: Int = 1,
	val exportedAt: String = "",
	val store: Store,
	val icons: Map<String, String> = emptyMap(),
) {
	companion object { const val FORMAT = "quick-dash-backup" }
}

object BackupIo {
	private val json = Json { ignoreUnknownKeys = true; encodeDefaults = true; prettyPrint = true }

	/** Writes the backup to a document the user picked. Runs off the main thread. */
	fun export(ctx: Context, store: Store, uri: Uri) {
		val icons = HashMap<String, String>()
		for (t in store.tiles) {
			val f = IconStore.file(ctx, t.id)
			if (t.hasIcon && f.exists()) icons[t.id] = Base64.encodeToString(f.readBytes(), Base64.NO_WRAP)
		}
		val text = json.encodeToString(Backup.serializer(), Backup(exportedAt = java.time.Instant.now().toString(), store = store, icons = icons))
		ctx.contentResolver.openOutputStream(uri, "wt")!!.use { it.write(text.toByteArray(Charsets.UTF_8)) }
	}

	/** Reads and validates a backup. Throws with a readable message when it is not one of ours. */
	fun read(ctx: Context, uri: Uri): Backup {
		val text = ctx.contentResolver.openInputStream(uri)!!.use { it.readBytes().toString(Charsets.UTF_8) }
		val b = try { json.decodeFromString(Backup.serializer(), text) } catch (e: Exception) { throw IllegalArgumentException("Not a quick-dash backup") }
		if (b.format != Backup.FORMAT) throw IllegalArgumentException("Not a quick-dash backup")
		if (b.version > 1) throw IllegalArgumentException("Backup is from a newer version of the app")
		if (b.store.groups.isEmpty()) throw IllegalArgumentException("Backup has no groups")
		return b
	}

	/** Drops tiles of unknown groups and forgets icons that are not in the file. */
	fun clean(b: Backup): Store {
		val ids = b.store.groups.map { it.id }.toSet()
		val tiles = b.store.tiles.filter { it.groupId in ids }.map { if (it.hasIcon && it.id !in b.icons) it.copy(hasIcon = false) else it }
			.map { if (TileSize.valid(it.w, it.h)) it else it.copy(w = 1, h = 1) }
		return b.store.copy(tiles = tiles)
	}

	/** Replaces every stored tile image with the ones from the backup. */
	fun writeIcons(ctx: Context, old: Store, store: Store, b: Backup) {
		old.tiles.forEach { IconStore.delete(ctx, it.id) }
		for (t in store.tiles) {
			val enc = b.icons[t.id] ?: continue
			val bytes = Base64.decode(enc, Base64.DEFAULT)
			BitmapFactory.decodeByteArray(bytes, 0, bytes.size)?.let { IconStore.save(ctx, t.id, it) }
		}
	}
}
