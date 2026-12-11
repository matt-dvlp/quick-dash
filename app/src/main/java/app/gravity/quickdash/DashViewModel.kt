package app.gravity.quickdash

import android.app.Application
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import java.io.File

/** A link handed to the app from outside (Share menu). */
data class Shared(val url: String, val title: String?)

class DashViewModel(app: Application) : AndroidViewModel(app) {
	private val repo = LinkRepo(File(app.filesDir, "links.json"))
	private val _state = MutableStateFlow<Store?>(null)
	val state: StateFlow<Store?> = _state.asStateFlow()
	private val saveLock = Mutex()

	private val _shared = MutableStateFlow<Shared?>(null)
	val shared: StateFlow<Shared?> = _shared.asStateFlow()

	fun share(s: Shared?) { _shared.value = s }

	init {
		viewModelScope.launch(Dispatchers.IO) { _state.value = repo.load() }
	}

	private fun change(f: (Store) -> Store) {
		val cur = _state.value ?: return
		_state.value = f(cur)
		viewModelScope.launch(Dispatchers.IO) {
			// Always write the latest state, so out-of-order launches cannot save stale data.
			saveLock.withLock { _state.value?.let { repo.save(it) } }
		}
	}

	fun addGroup(name: String) = change { it.copy(groups = it.groups + Group(name = name)) }

	fun renameGroup(id: String, name: String) = change { st ->
		st.copy(groups = st.groups.map { if (it.id == id) it.copy(name = name) else it })
	}

	/** Swap a group with its neighbour (delta -1 = earlier, +1 = later). */
	fun moveGroup(id: String, delta: Int) = change { st ->
		val i = st.groups.indexOfFirst { it.id == id }
		val j = i + delta
		if (i < 0 || j !in st.groups.indices) st else {
			val l = st.groups.toMutableList()
			l[i] = st.groups[j].also { l[j] = st.groups[i] }
			st.copy(groups = l)
		}
	}

	/** Deletes a group together with its links (and their cached icon images). Keeps at least one group. */
	fun deleteGroup(id: String) {
		val cur = _state.value ?: return
		if (cur.groups.size <= 1) return
		val gone = cur.tiles.filter { it.groupId == id }
		change { st -> st.copy(groups = st.groups.filter { it.id != id }, tiles = st.tiles.filter { it.groupId != id }) }
		val ctx = getApplication<Application>()
		viewModelScope.launch(Dispatchers.IO) { gone.forEach { IconStore.delete(ctx, it.id) } }
	}

	/** Saves an edited tile. Changing group moves it to the end of the new group. */
	fun updateTile(t: Tile) = change { st ->
		val old = st.tiles.firstOrNull { it.id == t.id } ?: return@change st
		if (old.groupId == t.groupId) st.copy(tiles = st.tiles.map { if (it.id == t.id) t else it })
		else st.copy(tiles = st.tiles.filter { it.id != t.id } + t)
	}

	fun removeTile(id: String) {
		change { st -> st.copy(tiles = st.tiles.filter { it.id != id }) }
		val ctx = getApplication<Application>()
		viewModelScope.launch(Dispatchers.IO) { IconStore.delete(ctx, id) }
	}

	/** New order for the tiles of one group (ids in display order). */
	fun reorderTiles(groupId: String, ids: List<String>) = change { st ->
		val byId = st.tiles.associateBy { it.id }
		val ordered = ids.mapNotNull { byId[it] }
		if (ordered.size != st.tiles.count { it.groupId == groupId } || ordered.any { it.groupId != groupId }) st
		else {
			var k = 0
			st.copy(tiles = st.tiles.map { if (it.groupId == groupId) ordered[k++] else it })
		}
	}

	/** Replaces the whole store (settings import). Icons must already be written. */
	fun replaceAll(store: Store) = change { store }

	fun currentStore(): Store? = _state.value

	fun setSort(sort: String) = change { it.copy(sort = sort) }

	fun addTiles(list: List<Tile>) = change { it.copy(tiles = it.tiles + list) }

	fun addTile(tile: Tile) = change { it.copy(tiles = it.tiles + tile) }

	fun countOpen(tileId: String) = change { s ->
		s.copy(tiles = s.tiles.map { if (it.id == tileId) it.copy(opens = it.opens + 1) else it })
	}
}
