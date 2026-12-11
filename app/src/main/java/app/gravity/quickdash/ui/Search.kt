package app.gravity.quickdash.ui

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.text.BasicText
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import app.gravity.quickdash.Tile
import java.util.Locale

/** Full-screen search over every link in every group (name, address or package). */
@Composable
fun SearchScreen(
	tiles: List<Tile>,
	showOpens: Boolean,
	onOpen: (Tile) -> Unit,
	onClose: () -> Unit,
) {
	var q by remember { mutableStateOf("") }
	val focus = remember { FocusRequester() }
	BackHandler(onBack = onClose)
	LaunchedEffect(Unit) { focus.requestFocus() }
	val needle = q.trim().lowercase()
	val hits = if (needle.isEmpty()) tiles else tiles.filter {
		it.title.lowercase().contains(needle) ||
			(it.url?.lowercase()?.contains(needle) == true) ||
			(it.pkg?.lowercase()?.contains(needle) == true)
	}
	Column(Modifier.fillMaxSize().background(QdColors.Bg).statusBarsPadding().navigationBarsPadding().imePadding()) {
		Column(Modifier.padding(start = 16.dp, end = 16.dp, top = 14.dp, bottom = 10.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
			Row {
				Column(Modifier.weight(1f)) {
					BasicText(
						buildAnnotatedString {
							append("SEARCH")
							withStyle(SpanStyle(color = QdColors.Accent)) { append("_") }
						},
						style = TextStyle(fontFamily = QdFonts.Mono, fontWeight = FontWeight.SemiBold, fontSize = 30.sp, letterSpacing = (-1.2).sp, color = QdColors.Text),
					)
					BasicText(
						String.format(Locale.US, "%02d OF %02d LINKS", hits.size, tiles.size),
						style = TextStyle(fontFamily = QdFonts.Mono, fontSize = 11.sp, letterSpacing = 0.5.sp, color = QdColors.Muted),
					)
				}
				BasicText(
					"CLOSE",
					modifier = Modifier.clickable(onClick = onClose).padding(start = 12.dp, top = 8.dp, bottom = 8.dp),
					style = TextStyle(fontFamily = QdFonts.Mono, fontWeight = FontWeight.SemiBold, fontSize = 11.sp, letterSpacing = 1.sp, color = QdColors.Accent),
				)
			}
			QdField(q, { q = it }, "name or address", KeyboardType.Text, Modifier.focusRequester(focus))
		}
		Box(Modifier.fillMaxWidth().height(1.dp).background(QdColors.Line))
		TileGrid(
			tiles = hits,
			editing = false,
			onOpen = onOpen,
			onEdit = {},
			onRemove = {},
			onReorder = {},
			modifier = Modifier.weight(1f),
			showOpens = showOpens,
			emptyText = "NOTHING MATCHES",
			useSizes = false,
		)
	}
}
