package ir.sepehr.zadalmaad

import android.app.Activity
import android.graphics.Color
import android.os.Build
import android.os.Bundle
import android.view.View
import android.view.WindowManager
import android.widget.FrameLayout
import androidx.fragment.app.FragmentActivity
import org.godotengine.godot.Godot
import org.godotengine.godot.GodotFragment
import org.godotengine.godot.GodotHost
import org.godotengine.godot.plugin.GodotPlugin

/** Full-screen host for the embedded Godot Quran Garden game. */
class GodotGameActivity : FragmentActivity(), GodotHost {
    private var godotFragment: GodotFragment? = null

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        requestedOrientation = android.content.pm.ActivityInfo.SCREEN_ORIENTATION_PORTRAIT
        applyImmersiveGameMode()

        val container = FrameLayout(this).apply {
            id = View.generateViewId()
            setBackgroundColor(Color.rgb(223, 243, 255))
            fitsSystemWindows = false
        }
        setContentView(container)

        val existing = supportFragmentManager.findFragmentById(container.id)
        if (existing is GodotFragment) {
            godotFragment = existing
        } else {
            godotFragment = GodotFragment()
            supportFragmentManager.beginTransaction()
                .replace(container.id, godotFragment!!)
                .commitNowAllowingStateLoss()
        }
        window.decorView.post { applyImmersiveGameMode() }
    }

    private fun applyImmersiveGameMode() {
        window.statusBarColor = Color.TRANSPARENT
        window.navigationBarColor = Color.TRANSPARENT
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            window.isStatusBarContrastEnforced = false
            window.isNavigationBarContrastEnforced = false
        }
        window.addFlags(WindowManager.LayoutParams.FLAG_LAYOUT_NO_LIMITS)
        @Suppress("DEPRECATION")
        window.decorView.systemUiVisibility = (
            View.SYSTEM_UI_FLAG_FULLSCREEN
                or View.SYSTEM_UI_FLAG_HIDE_NAVIGATION
                or View.SYSTEM_UI_FLAG_IMMERSIVE_STICKY
                or View.SYSTEM_UI_FLAG_LAYOUT_STABLE
                or View.SYSTEM_UI_FLAG_LAYOUT_FULLSCREEN
                or View.SYSTEM_UI_FLAG_LAYOUT_HIDE_NAVIGATION
            )
    }

    override fun onWindowFocusChanged(hasFocus: Boolean) {
        super.onWindowFocusChanged(hasFocus)
        if (hasFocus) applyImmersiveGameMode()
    }

    override fun getActivity(): Activity = this
    override fun getGodot(): Godot? = godotFragment?.godot
    override fun getHostPlugins(godot: Godot): Set<GodotPlugin> = emptySet()
}
