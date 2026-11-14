package io.github.itsretropup.boomdroid.library

import android.content.Context
import android.content.Intent
import android.net.Uri
import android.provider.DocumentsContract
import androidx.activity.result.contract.ActivityResultContracts

/**
 * Android's file picker, set up so game files are easy to find.
 *
 * The plain picker had two problems on handhelds:
 *  1. It opens on "Recent", which only lists photos, videos and recent downloads. WADs are
 *     never there, so it looks as if your files are missing. We ask it to open at the top
 *     of the device's storage instead ([DocumentsContract.EXTRA_INITIAL_URI]).
 *  2. Some versions hide the device's own storage behind a "Show internal storage" menu
 *     option. The "SHOW_ADVANCED" extra turns that on. It isn't an official Android
 *     constant, but the system picker has read it for years; a picker that doesn't know
 *     it simply ignores it.
 *
 * We extend the ready-made OpenMultipleDocuments contract and only add to the Intent it builds.
 */
class GameFilePicker : ActivityResultContracts.OpenMultipleDocuments() {

    override fun createIntent(context: Context, input: Array<String>): Intent =
        super.createIntent(context, input)
            .putExtra("android.content.extra.SHOW_ADVANCED", true)
            .putExtra(DocumentsContract.EXTRA_INITIAL_URI, STORAGE_ROOT)

    companion object {
        /** The top folder of the built-in storage (what a file manager calls "Internal storage"). */
        private val STORAGE_ROOT: Uri = DocumentsContract.buildDocumentUri(
            "com.android.externalstorage.documents", "primary:",
        )

        // WADs have no official file type, so apps label them differently: usually
        // "application/octet-stream" (unknown binary data), sometimes nothing at all.
        // "*/*" means "show everything"; the Importer then checks what each file really is.
        // (This is a // comment on purpose: inside a /** */ comment, the "*/" in "*/*"
        // would end the comment early.)
        val ALL_FILES = arrayOf("*/*")
    }
}
