package io.github.itsretropup.boomdroid.library

import android.Manifest
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.net.Uri
import android.os.Build
import android.os.Environment
import android.provider.DocumentsContract
import android.provider.Settings
import java.io.File

/**
 * The one folder where BoomDroid keeps game files, mods, saves and settings, chosen by the
 * player in the onboarding wizard (see ui/OnboardingScreen.kt).
 *
 * The choice is saved in SharedPreferences: a small key/value file Android keeps for each
 * app, ideal for a handful of settings. [Storage] reads it to know where everything goes.
 */
object DataFolder {

    private const val PREFS = "settings"
    private const val KEY_PATH = "data_folder"

    /** The chosen folder, or null if the wizard hasn't run yet. */
    fun chosen(context: Context): File? =
        prefs(context).getString(KEY_PATH, null)?.let(::File)

    fun save(context: Context, folder: File) {
        // apply() writes in the background; commit() would wait. We read it back straight
        // away from memory, so apply() is enough.
        prefs(context).edit().putString(KEY_PATH, folder.absolutePath).apply()
    }

    /**
     * The folder inside BoomDroid's own Android/data area: needs no permission, but Android
     * deletes it when the app is uninstalled. It's where milestones 4 to 6 kept everything.
     */
    fun appFolder(context: Context): File = context.getExternalFilesDir(null) ?: context.filesDir

    /** True if [folder] is one of BoomDroid's own app folders (internal or on an SD card). */
    fun isAppFolder(context: Context, folder: File): Boolean =
        context.getExternalFilesDirs(null).filterNotNull().any { it.absolutePath == folder.absolutePath } ||
            folder.absolutePath == context.filesDir.absolutePath

    /** A folder BoomDroid suggests, with a name to show for it. */
    data class Suggestion(val label: String, val folder: File)

    /**
     * "BoomDroid" at the top of internal storage and of each SD card.
     *
     * How do we find SD cards? getExternalFilesDirs() returns BoomDroid's app folder on every
     * storage volume, like /storage/1A2B-3C4D/Android/data/<app>/files. Everything before
     * "/Android/" is that volume's top folder.
     */
    fun suggestions(context: Context): List<Suggestion> {
        val internal = Environment.getExternalStorageDirectory()
        val cards = context.getExternalFilesDirs(null).filterNotNull()
            .mapNotNull { FolderPaths.volumeRootOf(it) }
            .filter { it.absolutePath != internal.absolutePath }
        return listOf(Suggestion("Internal storage", File(internal, "BoomDroid"))) +
            cards.mapIndexed { i, card ->
                Suggestion(if (cards.size == 1) "SD card" else "SD card ${i + 1}", File(card, "BoomDroid"))
            }
    }

    /**
     * Turns the folder picker's answer into a real path (see [FolderPaths.pathForTreeId]).
     * Volume names come from the same getExternalFilesDirs() trick as [suggestions].
     */
    fun folderFromPicker(context: Context, treeUri: Uri): File? {
        val volumes = mutableMapOf("primary" to Environment.getExternalStorageDirectory().absolutePath)
        for (dir in context.getExternalFilesDirs(null).filterNotNull()) {
            val root = FolderPaths.volumeRootOf(dir) ?: continue
            volumes[root.name] = root.absolutePath   // an SD card's folder is named after its id
        }
        val treeId = DocumentsContract.getTreeDocumentId(treeUri)
        return FolderPaths.pathForTreeId(treeId, volumes)?.let(::File)
    }

    // --- Permission ----------------------------------------------------------------------------
    // Android lets every app use its own Android/data folder freely. A folder anywhere else
    // needs permission, and the engines need real file paths (fopen), so that means:
    //   Android 11 and newer: "All files access" (MANAGE_EXTERNAL_STORAGE), which the player
    //     turns on in a Settings screen we open for them.
    //   Android 10 and older (the Odin): the classic storage permission, asked with a pop-up.

    /** Whether BoomDroid may use [folder] right now. */
    fun hasAccess(context: Context, folder: File): Boolean = when {
        isAppFolder(context, folder) -> true
        Build.VERSION.SDK_INT >= Build.VERSION_CODES.R -> Environment.isExternalStorageManager()
        else -> context.checkSelfPermission(Manifest.permission.WRITE_EXTERNAL_STORAGE) ==
            PackageManager.PERMISSION_GRANTED
    }

    /** Android 11+: the Settings screen with BoomDroid's "All files access" switch. */
    fun allFilesAccessIntent(context: Context): Intent =
        Intent(Settings.ACTION_MANAGE_APP_ALL_FILES_ACCESS_PERMISSION, Uri.parse("package:${context.packageName}"))

    /** Whether the chosen folder exists and can be written (an SD card may have been removed). */
    fun isUsable(context: Context, folder: File): Boolean =
        hasAccess(context, folder) && (folder.isDirectory || folder.mkdirs()) && folder.canWrite()

    private fun prefs(context: Context) = context.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
}
