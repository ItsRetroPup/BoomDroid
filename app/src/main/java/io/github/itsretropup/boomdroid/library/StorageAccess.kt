package io.github.itsretropup.boomdroid.library

import android.Manifest
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.net.Uri
import android.os.Build
import android.os.Environment
import android.provider.Settings

/**
 * Permission to read and write the BoomDroid folder.
 *
 * The engines open files by path with plain C fopen(), like on a PC, so BoomDroid needs real
 * file access, not Android's newer "pick one file" system:
 *  - Android 11 and newer: "All files access", which you switch on in a Settings page.
 *    Emulator frontends do the same; Google Play restricts it, but BoomDroid ships on GitHub.
 *  - Android 10: the classic storage permission, asked with a normal pop-up.
 */
object StorageAccess {

    fun granted(context: Context): Boolean =
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
            Environment.isExternalStorageManager()
        } else {
            context.checkSelfPermission(Manifest.permission.WRITE_EXTERNAL_STORAGE) == PackageManager.PERMISSION_GRANTED
        }

    /** True when access is given on a Settings page (Android 11+), false when it's a pop-up. */
    val usesSettingsPage: Boolean get() = Build.VERSION.SDK_INT >= Build.VERSION_CODES.R

    /** The Android 10 pop-up's permissions. */
    val LEGACY_PERMISSIONS = arrayOf(Manifest.permission.READ_EXTERNAL_STORAGE, Manifest.permission.WRITE_EXTERNAL_STORAGE)

    /**
     * Opens the "All files access" page for BoomDroid. Some devices don't have the per-app page,
     * so if that fails we open the list of all apps with that permission instead.
     */
    fun openSettings(context: Context) {
        val forUs = Intent(Settings.ACTION_MANAGE_APP_ALL_FILES_ACCESS_PERMISSION, Uri.parse("package:${context.packageName}"))
        runCatching { context.startActivity(forUs) }
            .onFailure { context.startActivity(Intent(Settings.ACTION_MANAGE_ALL_FILES_ACCESS_PERMISSION)) }
    }
}
