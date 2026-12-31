package id.voicenusa

import android.Manifest
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue

class MainActivity : ComponentActivity() {
    private val controller get() = (application as NusaApplication).controller
    private val micRequest = registerForActivityResult(ActivityResultContracts.RequestPermission()) { controller.refresh() }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        controller.askMicPermission = { micRequest.launch(Manifest.permission.RECORD_AUDIO) }
        setContent {
            val state by controller.state.collectAsState()
            NusaApp(state, controller)
        }
    }

    override fun onResume() { super.onResume(); controller.refresh() }
    override fun onDestroy() { controller.askMicPermission = {}; super.onDestroy() }
}
