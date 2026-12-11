package app.gravity.quickdash.ui

import android.content.ActivityNotFoundException
import android.content.Context
import android.content.Intent
import android.graphics.Bitmap
import android.net.Uri
import android.widget.Toast
import androidx.activity.compose.BackHandler
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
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
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontWeight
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
	var addSheet by remember { mutableStateOf(false) }
	var addLink by remember { mutableStateOf<Shared?>(null) }
	var picker by remember { mutableStateOf(false) }
	BackHandler(sheet || addSheet) { sheet = false; addSheet = false }

	// A link shared into the app from the Share menu opens the "new link" page.
	val shared by vm.shared.collectAsStateWithLifecycle()
	LaunchedEffect(shared) {
		shared?.let { addLink = it; vm.share(null) }
	}

	LaunchedEffect(s.groups.size) {
		if (jumpToLast) {
			pager.animateScrollToPage(s.groups.size - 1)
			jumpToLast = false
		}
	}

	val page = pager.currentPage.coerceIn(0, s.groups.size - 1)
	val group = s.groups[page]
	val count = s.tiles.count { it.groupId == group.id }

	Box(Modifier.fillMaxSize().background(QdColors.Bg)) {
		Column(Modifier.fillMaxSize()) {
			Header(group.name, count, s.groups.size, page)
			HorizontalPager(pager, Modifier.weight(1f)) { p ->
				val g = s.groups[p]
				TileGrid(
					tiles = s.tiles.filter { it.groupId == g.id },
					onOpen = { t -> openTile(ctx, t); vm.countOpen(t.id) },
				)
			}
			Dock(
				onSearch = { soon(ctx) },
				onGroups = { sheet = true },
				onEdit = { soon(ctx) },
				onAdd = { addSheet = true },
			)
		}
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
				onNew = {
					vm.addGroup("Group ${s.groups.size + 1}")
					jumpToLast = true
					sheet = false
				},
				onDismiss = { sheet = false },
			)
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
private fun Header(name: String, count: Int, groups: Int, page: Int) {
	Column(Modifier.statusBarsPadding()) {
		Column(Modifier.padding(start = 16.dp, end = 16.dp, top = 14.dp, bottom = 10.dp)) {
			BasicText(
				buildAnnotatedString {
					append(name)
					withStyle(SpanStyle(color = QdColors.Accent)) { append("_") }
				},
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
				String.format(Locale.US, "%02d LINKS", count),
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

@Composable
private fun GroupSheet(store: Store, current: Int, onPick: (Int) -> Unit, onNew: () -> Unit, onDismiss: () -> Unit) {
	BottomSheet(onDismiss) {
		sheetLabel("GROUPS")
		store.groups.forEachIndexed { i, g ->
			val on = i == current
			val n = store.tiles.count { it.groupId == g.id }
			Row(
				Modifier
					.fillMaxWidth()
					.background(if (on) QdColors.Accent else QdColors.Surface)
					.clickable { onPick(i) }
					.padding(horizontal = 16.dp, vertical = 16.dp),
			) {
				BasicText(
					g.name,
					modifier = Modifier.weight(1f),
					maxLines = 1,
					style = TextStyle(fontFamily = QdFonts.Grotesk, fontWeight = FontWeight.Bold, fontSize = 18.sp, color = if (on) QdColors.OnAccent else QdColors.Text),
				)
				BasicText(
					String.format(Locale.US, "%02d", n),
					style = TextStyle(fontFamily = QdFonts.Mono, fontSize = 13.sp, color = if (on) QdColors.OnAccent else QdColors.Muted),
				)
			}
			Box(Modifier.fillMaxWidth().height(1.dp).background(QdColors.Line))
		}
		BasicText(
			"+ NEW GROUP",
			modifier = Modifier.fillMaxWidth().clickable(onClick = onNew).padding(horizontal = 16.dp, vertical = 18.dp),
			style = TextStyle(fontFamily = QdFonts.Mono, fontWeight = FontWeight.SemiBold, fontSize = 13.sp, letterSpacing = 1.sp, color = QdColors.Accent),
		)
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
	try {
		ctx.startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(u)).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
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
