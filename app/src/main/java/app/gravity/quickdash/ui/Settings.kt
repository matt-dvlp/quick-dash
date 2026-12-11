package app.gravity.quickdash.ui

import android.widget.Toast
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.BasicText
import androidx.compose.foundation.verticalScroll
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import app.gravity.quickdash.Backup
import app.gravity.quickdash.BackupIo
import app.gravity.quickdash.BuildConfig
import app.gravity.quickdash.DashViewModel
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.time.LocalDate

private class PendingImport(val backup: Backup, val groups: Int, val links: Int)

/** Full-screen settings: export / import everything, and About (version + build SHA). */
@Composable
fun SettingsScreen(vm: DashViewModel, onClose: () -> Unit) {
	val ctx = LocalContext.current
	val scope = rememberCoroutineScope()
	var pending by remember { mutableStateOf<PendingImport?>(null) }
	var busy by remember { mutableStateOf(false) }
	BackHandler(onBack = { if (pending != null) pending = null else onClose() })

	fun toast(m: String) = Toast.makeText(ctx, m, Toast.LENGTH_LONG).show()

	val exportPicker = rememberLauncherForActivityResult(ActivityResultContracts.CreateDocument("application/json")) { uri ->
		val store = vm.currentStore()
		if (uri == null || store == null) return@rememberLauncherForActivityResult
		busy = true
		scope.launch {
			val err = withContext(Dispatchers.IO) { runCatching { BackupIo.export(ctx, store, uri) }.exceptionOrNull() }
			busy = false
			toast(if (err == null) "Exported ${store.tiles.size} links" else "Export failed: ${err.message}")
		}
	}
	val importPicker = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
		if (uri == null) return@rememberLauncherForActivityResult
		busy = true
		scope.launch {
			val r = withContext(Dispatchers.IO) { runCatching { BackupIo.read(ctx, uri) } }
			busy = false
			r.onSuccess { b -> val s = BackupIo.clean(b); pending = PendingImport(b, s.groups.size, s.tiles.size) }
				.onFailure { toast(it.message ?: "Could not read that file") }
		}
	}

	Box(Modifier.fillMaxSize().background(QdColors.Bg)) {
		Column(Modifier.fillMaxSize()) {
			Column(Modifier.weight(1f).statusBarsPadding().verticalScroll(rememberScrollState())) {
				BasicText(
					"SETTINGS_",
					modifier = Modifier.padding(start = 16.dp, end = 16.dp, top = 14.dp, bottom = 18.dp),
					style = TextStyle(fontFamily = QdFonts.Mono, fontWeight = FontWeight.SemiBold, fontSize = 30.sp, letterSpacing = (-1.2).sp, color = QdColors.Text),
				)
				Section("BACKUP")
				SettingRow("EXPORT SETTINGS", "groups, links and icons to one file") {
					if (!busy) exportPicker.launch("quick-dash-${LocalDate.now()}.json")
				}
				SettingRow("IMPORT SETTINGS", "replaces everything on this phone") {
					if (!busy) importPicker.launch(arrayOf("*/*"))
				}
				Section("ABOUT")
				InfoRow("VERSION", BuildConfig.VERSION_NAME)
				InfoRow("BUILD", BuildConfig.GIT_SHA)
				InfoRow("BUILT", BuildConfig.BUILD_TIME)
				InfoRow("PACKAGE", BuildConfig.APPLICATION_ID)
			}
			Row(Modifier.fillMaxWidth().navigationBarsPadding().height(56.dp)) {
				BarButton("BACK", 1f, QdColors.Accent, QdColors.OnAccent, true, onClose)
			}
		}
		pending?.let { p ->
			ConfirmPrompt(
				title = "IMPORT ${p.links} LINK${if (p.links == 1) "" else "S"}?",
				body = "${p.groups} group${if (p.groups == 1) "" else "s"}. Everything on this phone now is replaced.",
				confirm = "IMPORT",
				onCancel = { pending = null },
			) {
				pending = null
				busy = true
				scope.launch {
					withContext(Dispatchers.IO) {
						val old = vm.currentStore()
						val s = BackupIo.clean(p.backup)
						if (old != null) BackupIo.writeIcons(ctx, old, s, p.backup)
						vm.replaceAll(s)
					}
					busy = false
					toast("Imported")
					onClose()
				}
			}
		}
	}
}

@Composable
private fun Section(label: String) {
	BasicText(
		label,
		modifier = Modifier.padding(start = 16.dp, top = 8.dp, bottom = 8.dp),
		style = TextStyle(fontFamily = QdFonts.Mono, fontWeight = FontWeight.SemiBold, fontSize = 11.sp, letterSpacing = 1.sp, color = QdColors.Muted),
	)
	Box(Modifier.fillMaxWidth().height(1.dp).background(QdColors.Line))
}

@Composable
private fun SettingRow(title: String, hint: String, onClick: () -> Unit) {
	Column(Modifier.fillMaxWidth().clickable(onClick = onClick).padding(horizontal = 16.dp, vertical = 14.dp)) {
		BasicText(title, style = TextStyle(fontFamily = QdFonts.Grotesk, fontWeight = FontWeight.Bold, fontSize = 18.sp, color = QdColors.Text))
		BasicText(hint, style = TextStyle(fontFamily = QdFonts.Mono, fontSize = 11.sp, color = QdColors.Muted))
	}
	Box(Modifier.fillMaxWidth().height(1.dp).background(QdColors.Line))
}

@Composable
private fun InfoRow(label: String, value: String) {
	Row(Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 12.dp)) {
		BasicText(label, modifier = Modifier.weight(1f), style = TextStyle(fontFamily = QdFonts.Mono, fontSize = 11.sp, letterSpacing = 1.sp, color = QdColors.Muted))
		BasicText(value, style = TextStyle(fontFamily = QdFonts.Mono, fontSize = 12.sp, color = QdColors.Text))
	}
	Box(Modifier.fillMaxWidth().height(1.dp).background(QdColors.Line))
}
