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

	fun addTiles(list: List<Tile>) = change { it.copy(tiles = it.tiles + list) }

	fun addTile(tile: Tile) = change { it.copy(tiles = it.tiles + tile) }

	fun countOpen(tileId: String) = change { s ->
		s.copy(tiles = s.tiles.map { if (it.id == tileId) it.copy(opens = it.opens + 1) else it })
	}
}
