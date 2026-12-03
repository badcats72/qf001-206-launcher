package fr.auto.launcher206

import android.app.Activity
import android.content.Intent
import android.os.Bundle

/** Bouton physique GPS : revenir à l'accueil et ouvrir Waze dans son cadre. */
class WazeShortcutActivity : Activity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        MainActivity.pendingOpenWaze = true
        startActivity(Intent(Intent.ACTION_MAIN).addCategory(Intent.CATEGORY_HOME)
            .setPackage(packageName)
            .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_NO_ANIMATION))
        MainActivity.current?.runAutostartIfPending()
        finish()
        overridePendingTransition(0, 0)
    }
}
