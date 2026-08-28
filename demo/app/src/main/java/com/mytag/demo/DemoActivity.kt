package com.mytag.demo

import android.graphics.Color
import android.view.View
import android.view.ViewGroup
import androidx.appcompat.app.AppCompatActivity
import androidx.core.graphics.Insets
import androidx.core.view.ViewCompat
import androidx.core.view.WindowCompat
import androidx.core.view.WindowInsetsCompat
import androidx.core.view.WindowInsetsControllerCompat
import androidx.core.view.updateLayoutParams
import com.mytag.demo.databinding.ActivityDemoHostBinding
import com.mytag.sdk.TagError

abstract class DemoActivity : AppCompatActivity() {
    protected fun bindScreen(root: View, title: String, showBack: Boolean = true) {
        WindowCompat.setDecorFitsSystemWindows(window, false)
        window.statusBarColor = Color.TRANSPARENT
        window.navigationBarColor = Color.TRANSPARENT

        val host = ActivityDemoHostBinding.inflate(layoutInflater)
        host.contentContainer.addView(
            root,
            ViewGroup.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT,
                ViewGroup.LayoutParams.MATCH_PARENT
            )
        )
        setContentView(host.root)
        setSupportActionBar(host.toolbar)
        supportActionBar?.apply {
            this.title = title
            setDisplayHomeAsUpEnabled(showBack)
            setHomeButtonEnabled(showBack)
        }

        WindowInsetsControllerCompat(window, host.root).apply {
            isAppearanceLightStatusBars = false
            isAppearanceLightNavigationBars = true
        }

        val toolbarBaseHeight = host.toolbar.layoutParams.height
        val toolbarInitialPadding = Insets.of(
            host.toolbar.paddingLeft,
            host.toolbar.paddingTop,
            host.toolbar.paddingRight,
            host.toolbar.paddingBottom
        )
        ViewCompat.setOnApplyWindowInsetsListener(host.toolbar) { toolbar, windowInsets ->
            val topInsets = windowInsets.getInsets(
                WindowInsetsCompat.Type.statusBars() or WindowInsetsCompat.Type.displayCutout()
            )
            toolbar.updateLayoutParams {
                height = toolbarBaseHeight + topInsets.top
            }
            toolbar.setPadding(
                toolbarInitialPadding.left + topInsets.left,
                toolbarInitialPadding.top + topInsets.top,
                toolbarInitialPadding.right + topInsets.right,
                toolbarInitialPadding.bottom
            )
            windowInsets
        }

        val initialPadding = Insets.of(root.paddingLeft, root.paddingTop, root.paddingRight, root.paddingBottom)
        ViewCompat.setOnApplyWindowInsetsListener(root) { view, windowInsets ->
            val bars = windowInsets.getInsets(
                WindowInsetsCompat.Type.navigationBars() or
                    WindowInsetsCompat.Type.displayCutout() or
                    WindowInsetsCompat.Type.mandatorySystemGestures()
            )
            view.setPadding(
                initialPadding.left + bars.left,
                initialPadding.top + bars.top,
                initialPadding.right + bars.right,
                initialPadding.bottom + bars.bottom
            )
            windowInsets
        }
        ViewCompat.requestApplyInsets(host.root)
    }

    override fun onSupportNavigateUp(): Boolean {
        @Suppress("DEPRECATION")
        onBackPressed()
        return true
    }

    protected fun renderError(error: TagError): String = "${error.code}: ${error.message}"
}
