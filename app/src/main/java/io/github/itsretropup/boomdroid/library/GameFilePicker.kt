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
 *     never there, so it looks as if your files are missing. We ask it to open in the
 *     Download folder instead ([DocumentsContract.EXTRA_INITIAL_URI]), where files copied
 *     or downloaded onto a handheld usually end up. You can still go anywhere from there.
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
            .putExtra(DocumentsContract.EXTRA_INITIAL_URI, DOWNLOAD_FOLDER)

    companion object {
        /**
         * The Download folder of the built-in storage. A document Uri names a "provider" (here
         * Android's own storage provider) and a document ID inside it: "primary:" is the top of
         * the built-in storage, and "primary:Download" the Download folder in it.
         */
        private val DOWNLOAD_FOLDER: Uri = DocumentsContract.buildDocumentUri(
            "com.android.externalstorage.documents", "primary:Download",
        )

        // WADs have no official file type, so apps label them differently: usually
        // "application/octet-stream" (unknown binary data), sometimes nothing at all.
        // "*/*" means "show everything"; the Importer then checks what each file really is.
        // (This is a // comment on purpose: inside a /** */ comment, the "*/" in "*/*"
        // would end the comment early.)
        val ALL_FILES = arrayOf("*/*")
    }
}
