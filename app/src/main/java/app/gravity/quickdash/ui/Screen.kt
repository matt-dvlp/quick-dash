package app.gravity.quickdash.ui

import android.content.ActivityNotFoundException
import android.content.Context
import android.content.Intent
import android.graphics.Bitmap
import android.net.Uri
import android.os.Build
import android.widget.Toast
import androidx.activity.compose.BackHandler
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.foundation.text.BasicText
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import app.gravity.quickdash.AppEntry
import app.gravity.quickdash.DashViewModel
import app.gravity.quickdash.PickerIcons
import app.gravity.quickdash.IconRenderer
import app.gravity.quickdash.IconStore
import app.gravity.quickdash.Shared
import app.gravity.quickdash.Store
import app.gravity.quickdash.Tile
import app.gravity.quickdash.newId
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import kotlinx.coroutines.launch
import java.util.Locale

@Composable
fun DashScreen(vm: DashViewModel) {
	val loaded by vm.state.collectAsStateWithLifecycle()
	val s = loaded
	if (s == null) {
		Box(Modifier.fillMaxSize().background(QdColors.Bg))
		return
	}
	val ctx = LocalContext.current
	val scope = rememberCoroutineScope()
	val pager = rememberPagerState { s.groups.size }
	var sheet by remember { mutableStateOf(false) }
	var jumpToLast by remember { mutableStateOf(false) }
	var pendingPage by remember { mutableStateOf<Int?>(null) }
	var prompt by remember { mutableStateOf<Prompt?>(null) }
	var addSheet by remember { mutableStateOf(false) }
	var addLink by remember { mutableStateOf<Shared?>(null) }
	var picker by remember { mutableStateOf(false) }
	var editing by remember { mutableStateOf(false) }
	var editTile by remember { mutableStateOf<Tile?>(null) }
	var searching by remember { mutableStateOf(false) }
	var settings by remember { mutableStateOf(false) }
	BackHandler(sheet || addSheet) { sheet = false; addSheet = false }
	BackHandler(editing && !sheet && !addSheet) { editing = false }

	// A link shared into the app from the Share menu opens the "new link" page.
	val shared by vm.shared.collectAsStateWithLifecycle()
	LaunchedEffect(shared) {
		shared?.let { addLink = it; vm.share(null) }
	}

	// After reorder/delete: keep the pager on the same group (instant jump once the list updated).
	LaunchedEffect(s.groups) {
		pendingPage?.let { pager.scrollToPage(it.coerceIn(0, s.groups.size - 1)); pendingPage = null }
	}
	LaunchedEffect(s.groups.size) {
		if (jumpToLast) {
			pager.animateScrollToPage(s.groups.size - 1)
			jumpToLast = false
		}
	}

	val page = pager.currentPage.coerceIn(0, s.groups.size - 1)
	val group = s.groups[page]
	// Edit mode always shows the manual order, so drag-reorder means what it says.
	val sortMode = if (editing) "manual" else s.sort
	val count = s.tiles.count { it.groupId == group.id }

	Box(Modifier.fillMaxSize().background(QdColors.Bg)) {
		Column(Modifier.fillMaxSize()) {
			Header(
				group.name, count, s.groups.size, page, editing, sortMode,
				onSort = { if (!editing) vm.setSort(nextSort(s.sort)) },
			)
			HorizontalPager(pager, Modifier.weight(1f)) { p ->
				val g = s.groups[p]
				TileGrid(
					tiles = sortTiles(s.tiles.filter { it.groupId == g.id }, sortMode),
					editing = editing,
					showOpens = sortMode == "opens",
					onOpen = { t -> openTile(ctx, t); vm.countOpen(t.id) },
					onEdit = { t -> editTile = t },
					onRemove = { t -> prompt = Prompt.RemoveTile(t.id, t.title) },
					onReorder = { ids -> vm.reorderTiles(g.id, ids) },
				)
			}
			Dock(
				editing = editing,
				onSearch = { searching = true },
				onGroups = { sheet = true },
				onEdit = { editing = !editing },
				onAdd = { addSheet = true },
			)
		}
		if (searching) {
			SearchScreen(
				tiles = sortTiles(s.tiles, s.sort),
				showOpens = s.sort == "opens",
				onOpen = { t -> searching = false; openTile(ctx, t); vm.countOpen(t.id) },
				onClose = { searching = false },
			)
		}
		if (settings) SettingsScreen(vm, onClose = { settings = false })
		if (addSheet) {
			BottomSheet(onDismiss = { addSheet = false }) {
				sheetLabel("ADD")
				SheetRow("WEB LINK", "paste or share a URL") { addSheet = false; addLink = Shared("", null) }
				SheetRow("APP FROM PHONE", "installed apps + web apps") { addSheet = false; picker = true }
			}
		}
		if (sheet) {
			GroupSheet(
				store = s,
				current = page,
				onPick = { i -> sheet = false; scope.launch { pager.animateScrollToPage(i) } },
				onNew = { prompt = Prompt.NewGroup },
				onSettings = { sheet = false; settings = true },
				onRename = { i -> prompt = Prompt.Rename(s.groups[i].id, s.groups[i].name) },
				onMove = { i, d ->
					vm.moveGroup(s.groups[i].id, d)
					pendingPage = when (page) { i -> i + d; i + d -> i; else -> page }
				},
				onDelete = { i -> prompt = Prompt.Delete(s.groups[i].id, s.groups[i].name, s.tiles.count { it.groupId == s.groups[i].id }) },
				onDismiss = { sheet = false },
			)
		}
		editTile?.let { t ->
			EditTileScreen(
				tile = t,
				groups = s.groups,
				onCancel = { editTile = null },
				onRemove = { prompt = Prompt.RemoveTile(t.id, t.title) },
				onSave = { updated, change, fresh ->
					editTile = null
					scope.launch {
						val saved = withContext(Dispatchers.IO) {
							when (change) {
								IconChange.NEW -> if (fresh != null) {
									IconStore.save(ctx, updated.id, fresh.bitmap)
									updated.copy(hasIcon = true, color = fresh.color)
								} else updated
								IconChange.LETTER -> { IconStore.delete(ctx, updated.id); updated.copy(hasIcon = false, color = null) }
								IconChange.KEEP -> updated
							}
						}
						vm.updateTile(saved)
					}
				},
			)
		}
		prompt?.let { p ->
			when (p) {
				is Prompt.NewGroup -> NamePrompt("NEW GROUP", "", "OK", onCancel = { prompt = null }) { name ->
					prompt = null
					vm.addGroup(name)
					jumpToLast = true
					sheet = false
				}
				is Prompt.Rename -> NamePrompt("RENAME GROUP", p.name, "SAVE", onCancel = { prompt = null }) { name ->
					prompt = null
					vm.renameGroup(p.id, name)
				}
				is Prompt.RemoveTile -> ConfirmPrompt(
					title = "REMOVE ${p.name.uppercase()}?",
					body = "It disappears from the dashboard. The site or app itself is not touched.",
					confirm = "REMOVE",
					onCancel = { prompt = null },
				) {
					prompt = null
					editTile = null
					vm.removeTile(p.id)
				}
				is Prompt.Delete -> ConfirmPrompt(
					title = "DELETE ${p.name.uppercase()}?",
					body = if (p.links == 0) "This group is empty." else "Its ${p.links} link${if (p.links == 1) "" else "s"} will be deleted too.",
					confirm = "DELETE",
					onCancel = { prompt = null },
				) {
					val idx = s.groups.indexOfFirst { it.id == p.id }
					prompt = null
					if (idx in 0 until page) pendingPage = page - 1 else if (idx == page) pendingPage = page
					vm.deleteGroup(p.id)
				}
			}
		}
		if (picker) {
			AppPicker(
				existing = s.tiles.filter { it.groupId == group.id }.mapNotNull { it.pkg }.toSet(),
				groupName = group.name,
				onCancel = { picker = false },
				onConfirm = { list ->
					picker = false
					scope.launch {
						val tiles = withContext(Dispatchers.IO) { list.map { buildAppTile(ctx, it, group.id) } }
						vm.addTiles(tiles)
					}
				},
			)
		}
		addLink?.let { link ->
			AddLinkScreen(
				initialUrl = link.url,
				initialTitle = link.title,
				groupName = group.name,
				onCancel = { addLink = null },
				onSave = { url, name, icon ->
					addLink = null
					scope.launch {
						val tile = withContext(Dispatchers.IO) { buildTile(ctx, url, name, icon, group.id) }
						vm.addTile(tile)
					}
				},
			)
		}
	}
}

@Composable
private fun Header(name: String, count: Int, groups: Int, page: Int, editing: Boolean, sort: String, onSort: () -> Unit) {
	Column(Modifier.statusBarsPadding()) {
		Column(Modifier.padding(start = 16.dp, end = 16.dp, top = 14.dp, bottom = 10.dp)) {
			Row(verticalAlignment = Alignment.CenterVertically) {
				BasicText(
					buildAnnotatedString {
						append(name)
						withStyle(SpanStyle(color = QdColors.Accent)) { append("_") }
					},
					modifier = Modifier.weight(1f),
					maxLines = 1,
					style = TextStyle(
						fontFamily = QdFonts.Mono,
						fontWeight = FontWeight.SemiBold,
						fontSize = 30.sp,
						letterSpacing = (-1.2).sp,
						color = QdColors.Text,
					),
				)
				BasicText(
					"SORT: " + sortLabel(sort),
					modifier = Modifier.clickable(onClick = onSort).padding(start = 12.dp, top = 10.dp, bottom = 10.dp),
					style = TextStyle(
						fontFamily = QdFonts.Mono,
						fontWeight = FontWeight.SemiBold,
						fontSize = 11.sp,
						letterSpacing = 1.sp,
						color = if (editing) QdColors.Muted else QdColors.Accent,
					),
				)
			}
			BasicText(
				String.format(Locale.US, "%02d LINKS", count) + if (editing) "  ·  EDITING: DRAG TO REORDER, TAP TO EDIT" else "",
				style = TextStyle(
					fontFamily = QdFonts.Mono,
					fontSize = 11.sp,
					letterSpacing = 0.5.sp,
					color = QdColors.Muted,
				),
			)
		}
		Row(Modifier.fillMaxWidth().padding(start = 16.dp, end = 16.dp, bottom = 12.dp), horizontalArrangement = Arrangement.spacedBy(2.dp)) {
			repeat(groups) { i ->
				Box(
					Modifier
						.weight(1f)
						.height(3.dp)
						.background(if (i == page) QdColors.Accent else QdColors.Line),
				)
			}
		}
	}
}

@Composable
private fun BottomSheet(onDismiss: () -> Unit, content: @Composable ColumnScope.() -> Unit) {
	val none = remember { MutableInteractionSource() }
	Box(
		Modifier
			.fillMaxSize()
			.background(Color(0xB3000000))
			.clickable(interactionSource = none, indication = null, onClick = onDismiss),
		contentAlignment = Alignment.BottomCenter,
	) {
		Column(
			Modifier
				.fillMaxWidth()
				.background(QdColors.Surface)
				.clickable(interactionSource = none, indication = null) {}
				.navigationBarsPadding(),
		) {
			Box(Modifier.fillMaxWidth().height(1.dp).background(QdColors.Line))
			content()
		}
	}
}

@Composable
private fun SheetRow(title: String, hint: String, onClick: () -> Unit) {
	Row(Modifier.fillMaxWidth().clickable(onClick = onClick).padding(horizontal = 16.dp, vertical = 16.dp)) {
		BasicText(
			title,
			modifier = Modifier.weight(1f),
			style = TextStyle(fontFamily = QdFonts.Grotesk, fontWeight = FontWeight.Bold, fontSize = 18.sp, color = QdColors.Text),
		)
		BasicText(hint, style = TextStyle(fontFamily = QdFonts.Mono, fontSize = 11.sp, color = QdColors.Muted))
	}
	Box(Modifier.fillMaxWidth().height(1.dp).background(QdColors.Line))
}

private sealed class Prompt {
	data object NewGroup : Prompt()
	class Rename(val id: String, val name: String) : Prompt()
	class Delete(val id: String, val name: String, val links: Int) : Prompt()
	class RemoveTile(val id: String, val name: String) : Prompt()
}

@Composable
private fun GroupSheet(
	store: Store,
	current: Int,
	onPick: (Int) -> Unit,
	onNew: () -> Unit,
	onSettings: () -> Unit,
	onRename: (Int) -> Unit,
	onMove: (Int, Int) -> Unit,
	onDelete: (Int) -> Unit,
	onDismiss: () -> Unit,
) {
	var editing by remember { mutableStateOf(false) }
	BottomSheet(onDismiss) {
		Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
			Box(Modifier.weight(1f)) { sheetLabel("GROUPS") }
			BasicText(
				if (editing) "DONE" else "EDIT",
				modifier = Modifier.clickable { editing = !editing }.padding(horizontal = 16.dp, vertical = 14.dp),
				style = TextStyle(fontFamily = QdFonts.Mono, fontWeight = FontWeight.SemiBold, fontSize = 11.sp, letterSpacing = 1.sp, color = QdColors.Accent),
			)
		}
		store.groups.forEachIndexed { i, g ->
			val on = i == current
			val n = store.tiles.count { it.groupId == g.id }
			val fg = if (on) QdColors.OnAccent else QdColors.Text
			Row(
				Modifier
					.fillMaxWidth()
					.background(if (on) QdColors.Accent else QdColors.Surface)
					.clickable { if (editing) onRename(i) else onPick(i) }
					.padding(start = 16.dp, top = 6.dp, bottom = 6.dp, end = if (editing) 8.dp else 16.dp),
				verticalAlignment = Alignment.CenterVertically,
			) {
				Column(Modifier.weight(1f).padding(vertical = 6.dp)) {
					BasicText(
						g.name,
						maxLines = 1,
						style = TextStyle(fontFamily = QdFonts.Grotesk, fontWeight = FontWeight.Bold, fontSize = 18.sp, color = fg),
					)
					if (editing) {
						BasicText("TAP TO RENAME", style = TextStyle(fontFamily = QdFonts.Mono, fontSize = 9.5.sp, letterSpacing = 0.5.sp, color = if (on) QdColors.OnAccent else QdColors.Muted))
					}
				}
				if (editing) {
					SquareButton("▲", fg, i > 0) { onMove(i, -1) }
					SquareButton("▼", fg, i < store.groups.size - 1) { onMove(i, 1) }
					SquareButton("✕", fg, store.groups.size > 1) { onDelete(i) }
				} else {
					BasicText(
						String.format(Locale.US, "%02d", n),
						style = TextStyle(fontFamily = QdFonts.Mono, fontSize = 13.sp, color = if (on) QdColors.OnAccent else QdColors.Muted),
					)
				}
			}
			Box(Modifier.fillMaxWidth().height(1.dp).background(QdColors.Line))
		}
		BasicText(
			"+ NEW GROUP",
			modifier = Modifier.fillMaxWidth().clickable(onClick = onNew).padding(horizontal = 16.dp, vertical = 18.dp),
			style = TextStyle(fontFamily = QdFonts.Mono, fontWeight = FontWeight.SemiBold, fontSize = 13.sp, letterSpacing = 1.sp, color = QdColors.Accent),
		)
		Box(Modifier.fillMaxWidth().height(1.dp).background(QdColors.Line))
		BasicText(
			"SETTINGS  ·  EXPORT / IMPORT / ABOUT",
			modifier = Modifier.fillMaxWidth().clickable(onClick = onSettings).padding(horizontal = 16.dp, vertical = 18.dp),
			style = TextStyle(fontFamily = QdFonts.Mono, fontWeight = FontWeight.SemiBold, fontSize = 12.sp, letterSpacing = 1.sp, color = QdColors.Muted),
		)
	}
}

@Composable
private fun SquareButton(glyph: String, color: Color, enabled: Boolean, onClick: () -> Unit) {
	Box(
		Modifier
			.size(44.dp)
			.clickable(enabled = enabled, onClick = onClick),
		contentAlignment = Alignment.Center,
	) {
		BasicText(glyph, style = TextStyle(fontFamily = QdFonts.Mono, fontSize = 15.sp, color = if (enabled) color else color.copy(alpha = 0.25f)))
	}
}

/** Centred card with one text field (new group / rename). */
@Composable
private fun NamePrompt(title: String, initial: String, okLabel: String, onCancel: () -> Unit, onOk: (String) -> Unit) {
	var text by remember { mutableStateOf(initial) }
	val focus = remember { FocusRequester() }
	val none = remember { MutableInteractionSource() }
	BackHandler(onBack = onCancel)
	LaunchedEffect(Unit) { focus.requestFocus() }
	val valid = text.isNotBlank()
	Box(
		Modifier
			.fillMaxSize()
			.background(Color(0xB3000000))
			.clickable(interactionSource = none, indication = null, onClick = onCancel)
			.imePadding(),
		contentAlignment = Alignment.Center,
	) {
		Column(
			Modifier
				.padding(horizontal = 24.dp)
				.fillMaxWidth()
				.background(QdColors.Surface)
				.border(1.dp, QdColors.Line)
				.clickable(interactionSource = none, indication = null) {},
		) {
			Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
				FieldLabel(title)
				QdField(text, { if (it.length <= 24) text = it }, "name", KeyboardType.Text, Modifier.focusRequester(focus))
			}
			Row(Modifier.fillMaxWidth().height(56.dp)) {
				BarButton("CANCEL", 1f, QdColors.Surface, QdColors.Text, true, onCancel)
				BarButton(okLabel, 1f, if (valid) QdColors.Accent else QdColors.Surface2, if (valid) QdColors.OnAccent else QdColors.Muted, valid) { onOk(text.trim()) }
			}
		}
	}
}

@Composable
fun ConfirmPrompt(title: String, body: String, confirm: String, onCancel: () -> Unit, onConfirm: () -> Unit) {
	val none = remember { MutableInteractionSource() }
	BackHandler(onBack = onCancel)
	Box(
		Modifier
			.fillMaxSize()
			.background(Color(0xB3000000))
			.clickable(interactionSource = none, indication = null, onClick = onCancel),
		contentAlignment = Alignment.Center,
	) {
		Column(
			Modifier
				.padding(horizontal = 24.dp)
				.fillMaxWidth()
				.background(QdColors.Surface)
				.border(1.dp, QdColors.Line)
				.clickable(interactionSource = none, indication = null) {},
		) {
			Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
				BasicText(title, style = TextStyle(fontFamily = QdFonts.Grotesk, fontWeight = FontWeight.Bold, fontSize = 18.sp, color = QdColors.Text))
				BasicText(body, style = TextStyle(fontFamily = QdFonts.Mono, fontSize = 12.sp, color = QdColors.Muted))
			}
			Row(Modifier.fillMaxWidth().height(56.dp)) {
				BarButton("CANCEL", 1f, QdColors.Surface, QdColors.Text, true, onCancel)
				BarButton(confirm, 1f, QdColors.Accent, QdColors.OnAccent, true, onConfirm)
			}
		}
	}
}

@Composable
private fun sheetLabel(text: String) {
	BasicText(
		text,
		modifier = Modifier.padding(start = 16.dp, top = 14.dp, bottom = 10.dp),
		style = TextStyle(fontFamily = QdFonts.Mono, fontWeight = FontWeight.SemiBold, fontSize = 11.sp, letterSpacing = 1.sp, color = QdColors.Muted),
	)
}

private fun nextSort(s: String) = when (s) { "manual" -> "opens"; "opens" -> "name"; else -> "manual" }

private fun sortLabel(s: String) = when (s) { "opens" -> "MOST OPENED"; "name" -> "A-Z"; else -> "MANUAL" }

/** Display order: manual keeps the stored order; opens = most opened first (stable); name = A-Z. */
private fun sortTiles(list: List<Tile>, sort: String): List<Tile> = when (sort) {
	"opens" -> list.sortedByDescending { it.opens }
	"name" -> list.sortedBy { it.title.lowercase() }
	else -> list
}

private fun soon(ctx: Context) = Toast.makeText(ctx, "Coming in a next build", Toast.LENGTH_SHORT).show()

private fun openTile(ctx: Context, t: Tile) {
	val pkg = t.pkg
	if (pkg != null) {
		val i = ctx.packageManager.getLaunchIntentForPackage(pkg)
		if (i == null) Toast.makeText(ctx, "App not installed", Toast.LENGTH_SHORT).show()
		else ctx.startActivity(i.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
		return
	}
	val u = t.url ?: return
	val uri = Uri.parse(u)
	try {
		if (t.openWith == "browser") {
			val i = Intent(Intent.ACTION_VIEW, uri).apply {
				selector = Intent(Intent.ACTION_MAIN).addCategory(Intent.CATEGORY_APP_BROWSER)
				addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
			}
			ctx.startActivity(i)
		} else {
			// Auto: an installed app that handles the link (API 30+), else whatever opens it (browser).
			var started = false
			if (Build.VERSION.SDK_INT >= 30) {
				try {
					ctx.startActivity(
						Intent(Intent.ACTION_VIEW, uri)
							.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_REQUIRE_NON_BROWSER),
					)
					started = true
				} catch (e: ActivityNotFoundException) {
					// no handler app: fall through to the browser
				}
			}
			if (!started) ctx.startActivity(Intent(Intent.ACTION_VIEW, uri).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
		}
	} catch (e: ActivityNotFoundException) {
		Toast.makeText(ctx, "No app can open this link", Toast.LENGTH_SHORT).show()
	}
}

/** Renders + stores the icon (if any) and returns the tile. Runs off the main thread. */
private fun buildTile(ctx: Context, url: String, name: String, icon: Bitmap?, groupId: String): Tile {
	val id = newId()
	if (icon == null) return Tile(id = id, title = name, url = url, groupId = groupId)
	val r = IconRenderer.renderLogo(icon)
	IconStore.save(ctx, id, r.bitmap)
	return Tile(id = id, title = name, url = url, groupId = groupId, hasIcon = true, color = r.color)
}

private fun buildAppTile(ctx: Context, e: AppEntry, groupId: String): Tile {
	val id = newId()
	val r = PickerIcons.get(ctx, e)
	IconStore.save(ctx, id, r.bitmap)
	return Tile(id = id, title = e.label, pkg = e.pkg, groupId = groupId, hasIcon = true, color = r.color)
}
