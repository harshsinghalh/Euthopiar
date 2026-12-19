package com.euthopiar.ui.player

import android.os.Bundle
import android.widget.*
import android.view.ViewGroup.LayoutParams.MATCH_PARENT
import androidx.activity.ComponentActivity
import androidx.activity.enableEdgeToEdge
import androidx.core.view.ViewCompat
import androidx.core.view.WindowInsetsCompat

/** Keep the effect library out of the playback renderer and destroy it on exit. */
class EffectsActivity : ComponentActivity() {
    private var studio: SakugaWeb? = null
    override fun onCreate(state: Bundle?) {
        super.onCreate(state)
        enableEdgeToEdge()
        val holder = FrameLayout(this)
        holder.setBackgroundColor(0xfff6f5ff.toInt())
        setContentView(holder)
        ViewCompat.setOnApplyWindowInsetsListener(holder) { view, insets ->
            val i = insets.getInsets(WindowInsetsCompat.Type.systemBars() or
                WindowInsetsCompat.Type.displayCutout() or WindowInsetsCompat.Type.ime())
            view.setPadding(i.left, i.top, i.right, i.bottom)
            insets
        }
        fun fail() {
            if (isFinishing || isDestroyed) return
            Toast.makeText(this, "Update Android System WebView to use the motion library.", Toast.LENGTH_LONG).show()
            finish()
        }
        runCatching {
            val web = SakugaWeb(this, false) { if (!it) fail() }
            studio = web
            holder.addView(web, MATCH_PARENT, MATCH_PARENT)
        }.onFailure { fail() }
    }
    override fun onPause() { studio?.onPause(); super.onPause() }
    override fun onResume() { super.onResume(); studio?.onResume() }
    override fun onDestroy() {
        studio?.let {
            (it.parent as? FrameLayout)?.removeView(it)
            it.release()
        }
        studio = null
        super.onDestroy()
    }
}
