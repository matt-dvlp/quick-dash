package app.gravity.quickdash

import android.content.Intent
import android.graphics.Color
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.SystemBarStyle
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.viewModels
import app.gravity.quickdash.ui.DashScreen

class MainActivity : ComponentActivity() {
	private val vm: DashViewModel by viewModels()

	override fun onCreate(savedInstanceState: Bundle?) {
		super.onCreate(savedInstanceState)
		// Dark-only theme: always light system-bar icons.
		enableEdgeToEdge(
			statusBarStyle = SystemBarStyle.dark(Color.TRANSPARENT),
			navigationBarStyle = SystemBarStyle.dark(Color.TRANSPARENT),
		)
		if (savedInstanceState == null) handleShare(intent)
		setContent { DashScreen(vm) }
	}

	override fun onNewIntent(intent: Intent) {
		super.onNewIntent(intent)
		handleShare(intent)
	}

	/** Share → quick-dash from Chrome etc.: pull the first URL out of the shared text. */
	private fun handleShare(i: Intent?) {
		if (i?.action != Intent.ACTION_SEND) return
		val text = i.getStringExtra(Intent.EXTRA_TEXT) ?: return
		val url = Regex("https?://\\S+").find(text)?.value ?: text.trim().takeIf { LinkFetch.normalise(it) != null } ?: return
		val title = i.getStringExtra(Intent.EXTRA_SUBJECT)?.takeIf { it.isNotBlank() }
		vm.share(Shared(url, title))
	}
}
