package ir.sepehr.zadalmaad

import android.app.Activity
import android.os.Bundle
import android.view.View
import android.widget.FrameLayout
import androidx.fragment.app.FragmentActivity
import org.godotengine.godot.Godot
import org.godotengine.godot.GodotFragment
import org.godotengine.godot.GodotHost
import org.godotengine.godot.plugin.GodotPlugin

/** Hosts the embedded Godot 4 Quran Garden project. */
class GodotGameActivity : FragmentActivity(), GodotHost {
    private var godotFragment: GodotFragment? = null

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        requestedOrientation = android.content.pm.ActivityInfo.SCREEN_ORIENTATION_PORTRAIT
        window.statusBarColor = android.graphics.Color.rgb(112, 190, 224)
        window.navigationBarColor = android.graphics.Color.rgb(18, 58, 91)
        val container = FrameLayout(this).apply {
            id = View.generateViewId()
            setBackgroundColor(android.graphics.Color.rgb(220, 242, 252))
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
    }

    override fun getActivity(): Activity = this
    override fun getGodot(): Godot? = godotFragment?.godot
    override fun getHostPlugins(godot: Godot): Set<GodotPlugin> = emptySet()
}
