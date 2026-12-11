package app.gravity.quickdash

import kotlinx.serialization.json.Json
import java.io.File

/** JSON file storage: filesDir/links.json, written atomically (tmp file, then rename). */
class LinkRepo(private val file: File) {
	private val json = Json {
		ignoreUnknownKeys = true
		encodeDefaults = true
		prettyPrint = true
	}

	fun load(): Store {
		if (!file.exists()) return seed()
		return try {
			val s = json.decodeFromString(Store.serializer(), file.readText())
			if (s.groups.isEmpty()) s.copy(groups = seed().groups) else s
		} catch (e: Exception) {
			// Keep the unreadable file for inspection instead of overwriting it silently.
			try { file.copyTo(File(file.parentFile, "links.corrupt.json"), overwrite = true) } catch (_: Exception) {}
			seed()
		}
	}

	fun save(store: Store) {
		val tmp = File(file.parentFile, file.name + ".tmp")
		tmp.writeText(json.encodeToString(Store.serializer(), store))
		if (!tmp.renameTo(file)) {
			file.delete()
			tmp.renameTo(file)
		}
	}

	private fun seed() = Store(groups = listOf(Group(name = "Home")))
}
