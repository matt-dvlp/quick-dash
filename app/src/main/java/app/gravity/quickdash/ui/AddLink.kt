package app.gravity.quickdash.ui

import android.graphics.Bitmap
import androidx.activity.compose.BackHandler
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.text.BasicText
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshotFlow
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import app.gravity.quickdash.IconRenderer
import app.gravity.quickdash.LinkFetch
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

/** Full-screen "new link" page: URL + name fields with a live preview of the tile. */
@Composable
fun AddLinkScreen(
	initialUrl: String,
	initialTitle: String?,
	groupName: String,
	onCancel: () -> Unit,
	onSave: (url: String, name: String, icon: Bitmap?) -> Unit,
) {
	var url by remember { mutableStateOf(initialUrl) }
	var name by remember { mutableStateOf(initialTitle ?: "") }
	var nameEdited by remember { mutableStateOf(initialTitle != null) }
	var icon by remember { mutableStateOf<Bitmap?>(null) }
	var busy by remember { mutableStateOf(false) }
	val scope = rememberCoroutineScope()
	val focus = remember { FocusRequester() }
	BackHandler(onBack = onCancel)

	LaunchedEffect(Unit) { if (initialUrl.isEmpty()) focus.requestFocus() }

	// Fetch title + icon shortly after the user stops typing (immediately for a shared link).
	LaunchedEffect(url) {
		val n = LinkFetch.normalise(url)
		if (n == null) {
			icon = null
			busy = false
			return@LaunchedEffect
		}
		if (url != initialUrl) delay(700)
		busy = true
		val r = LinkFetch.fetch(n)
		icon = r.icon
		if (!nameEdited) name = r.title ?: ""
		busy = false
	}

	val previewImage by produceState<ImageBitmap?>(null, icon) {
		value = icon?.let { b -> withContext(Dispatchers.Default) { IconRenderer.renderLogo(b).bitmap.asImageBitmap() } }
	}
	val valid = LinkFetch.normalise(url) != null

	Column(
		Modifier
			.fillMaxSize()
			.background(QdColors.Bg)
			.imePadding(),
	) {
		Column(Modifier.weight(1f).statusBarsPadding().padding(horizontal = 16.dp)) {
			BasicText(
				"NEW LINK_",
				modifier = Modifier.padding(top = 14.dp, bottom = 4.dp),
				style = TextStyle(fontFamily = QdFonts.Mono, fontWeight = FontWeight.SemiBold, fontSize = 30.sp, letterSpacing = (-1.2).sp, color = QdColors.Text),
			)
			BasicText(
				"INTO ${groupName.uppercase()}",
				modifier = Modifier.padding(bottom = 22.dp),
				style = TextStyle(fontFamily = QdFonts.Mono, fontSize = 11.sp, letterSpacing = 0.5.sp, color = QdColors.Muted),
			)
			Row(horizontalArrangement = Arrangement.spacedBy(16.dp)) {
				Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(14.dp)) {
					FieldLabel("URL")
					QdField(url, { url = it }, "example.com", KeyboardType.Uri, Modifier.focusRequester(focus))
					FieldLabel("NAME")
					QdField(name, { name = it; nameEdited = true }, if (busy) "loading…" else LinkFetch.hostOf(url), KeyboardType.Text)
				}
				Box(Modifier.size(112.dp).border(1.dp, QdColors.Line)) {
					TileFace(
						title = name.ifBlank { LinkFetch.hostOf(url).ifBlank { "?" } },
						color = null,
						image = previewImage,
						modifier = Modifier.fillMaxSize(),
					)
					if (busy) {
						Box(Modifier.fillMaxSize().background(Color(0x66000000)), contentAlignment = Alignment.Center) {
							BasicText("…", style = TextStyle(fontFamily = QdFonts.Mono, fontSize = 20.sp, color = Color.White))
						}
					}
				}
			}
			BasicText(
				if (valid) "ICON: ${if (previewImage != null) "FOUND" else if (busy) "LOOKING…" else "NONE, LETTER TILE"}" else "TYPE OR PASTE A WEB ADDRESS",
				modifier = Modifier.padding(top = 16.dp),
				style = TextStyle(fontFamily = QdFonts.Mono, fontSize = 11.sp, letterSpacing = 0.5.sp, color = QdColors.Muted),
			)
		}
		Column(Modifier.fillMaxWidth().background(QdColors.Surface).navigationBarsPadding()) {
			Box(Modifier.fillMaxWidth().height(1.dp).background(QdColors.Line))
			Row(Modifier.fillMaxWidth().height(66.dp)) {
				BarButton("CANCEL", 1f, QdColors.Surface, QdColors.Text, true, onCancel)
				BarButton("SAVE", 1.3f, if (valid) QdColors.Accent else QdColors.Surface2, if (valid) QdColors.OnAccent else QdColors.Muted, valid) {
					val n = LinkFetch.normalise(url) ?: return@BarButton
					scope.launch {
						if (busy) snapshotFlow { busy }.first { !it }
						onSave(n, name.trim().ifBlank { LinkFetch.hostOf(n) }, icon)
					}
				}
			}
		}
	}
}

@Composable
fun FieldLabel(text: String) {
	BasicText(text, style = TextStyle(fontFamily = QdFonts.Mono, fontWeight = FontWeight.SemiBold, fontSize = 10.5.sp, letterSpacing = 1.sp, color = QdColors.Muted))
}

@Composable
fun QdField(value: String, onChange: (String) -> Unit, placeholder: String, type: KeyboardType, modifier: Modifier = Modifier) {
	BasicTextField(
		value = value,
		onValueChange = onChange,
		singleLine = true,
		textStyle = TextStyle(fontFamily = QdFonts.Mono, fontSize = 14.sp, color = QdColors.Text),
		cursorBrush = SolidColor(QdColors.Accent),
		keyboardOptions = KeyboardOptions(keyboardType = type, imeAction = ImeAction.Done),
		modifier = modifier.fillMaxWidth(),
		decorationBox = { inner ->
			Box(
				Modifier
					.fillMaxWidth()
					.height(48.dp)
					.background(QdColors.Surface)
					.border(1.dp, QdColors.Line)
					.padding(horizontal = 12.dp),
				contentAlignment = Alignment.CenterStart,
			) {
				if (value.isEmpty()) {
					BasicText(placeholder, maxLines = 1, style = TextStyle(fontFamily = QdFonts.Mono, fontSize = 14.sp, color = QdColors.Muted.copy(alpha = 0.5f)))
				}
				inner()
			}
		},
	)
}

@Composable
fun androidx.compose.foundation.layout.RowScope.BarButton(label: String, weight: Float, bg: Color, fg: Color, enabled: Boolean, onClick: () -> Unit) {
	Box(
		Modifier
			.weight(weight)
			.fillMaxSize()
			.background(bg)
			.clickable(enabled = enabled, onClick = onClick),
		contentAlignment = Alignment.Center,
	) {
		BasicText(label, style = TextStyle(fontFamily = QdFonts.Mono, fontWeight = FontWeight.SemiBold, fontSize = 12.sp, letterSpacing = 1.2.sp, color = fg))
	}
}
