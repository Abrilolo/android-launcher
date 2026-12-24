package com.adrian.minimallauncher

import android.content.Intent
import android.os.Bundle
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.viewModels
import androidx.fragment.app.FragmentActivity
import com.adrian.minimallauncher.ui.LauncherScreen
import com.adrian.minimallauncher.viewmodel.LauncherViewModel

class MainActivity : FragmentActivity() {
    private val viewModel: LauncherViewModel by viewModels()

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        SystemWidgets.init(this)
        enableEdgeToEdge()
        setContent { LauncherScreen(viewModel) }
    }

    override fun onStart() {
        super.onStart()
        SystemWidgets.start()
    }

    override fun onStop() {
        SystemWidgets.stop()
        super.onStop()
    }

    // The widget host starts the setup screens itself, so their answer only arrives here.
    @Suppress("DEPRECATION")
    @Deprecated("Deprecated in Java")
    override fun onActivityResult(requestCode: Int, resultCode: Int, data: Intent?) {
        super.onActivityResult(requestCode, resultCode, data)
        SystemWidgets.onResult(this, requestCode, resultCode)
    }

    // Home button or gesture while the launcher is already showing: go back to the main page.
    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        if (intent.action == Intent.ACTION_MAIN && intent.hasCategory(Intent.CATEGORY_HOME)) viewModel.onHomePressed()
    }
}
