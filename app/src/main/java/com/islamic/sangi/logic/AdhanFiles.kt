package com.islamic.sangi.logic

import android.content.Context
import android.media.MediaMetadataRetriever
import android.net.Uri
import android.provider.OpenableColumns
import android.util.Log
import java.io.File
import java.io.FileOutputStream

/** Result of choosing an audio file. */
sealed interface ImportResult {
    /** Saved into the app; [name] is what the Adhan Sound row shows. */
    class Saved(val name: String) : ImportResult
    object TooBig : ImportResult
    object NotAudio : ImportResult
    object Failed : ImportResult
}

/**
 * Too big or not audio -> an error result; otherwise the file is copied into the app.
 *
 * The file is copied into the app's private storage ("adhan_custom"), so it keeps working after the original is
 * moved or deleted. It is written to a temp file first and renamed, so a failed copy never destroys the file
 * that was saved before (an IndexedDB put is all-or-nothing too).
 *
 * Blocking: call from a background thread.
 */
object AdhanFiles {
    fun importCustom(c: Context, uri: Uri): ImportResult {
        val app = c.applicationContext
        val cr = app.contentResolver

        val type: String? = try { cr.getType(uri) } catch (e: Exception) { null }
        var name: String? = null
        var size = -1L
        try {
            cr.query(uri, arrayOf(OpenableColumns.DISPLAY_NAME, OpenableColumns.SIZE), null, null, null)?.use { q ->
                if (q.moveToFirst()) {
                    val ni = q.getColumnIndex(OpenableColumns.DISPLAY_NAME)
                    val si = q.getColumnIndex(OpenableColumns.SIZE)
                    if (ni >= 0 && !q.isNull(ni)) name = q.getString(ni)
                    if (si >= 0 && !q.isNull(si)) size = q.getLong(si)
                }
            }
        } catch (e: Exception) {
            Log.w("AdhanFiles", "could not read name/size of the chosen file", e)
        }

        // 1) too big (when the provider tells the size; the copy below counts the bytes anyway)
        if (size > AdhanPlayer.MAX_FILE_BYTES) return ImportResult.TooBig

        // 2) "audio/*" is accepted as is. Android providers often label real audio as application/ogg,
        //    application/octet-stream or video/mp4 (.m4a), and an unknown type is accepted too:
        //    for those the saved file itself is checked for an audio track below.
        val isAudioType = type != null && type.startsWith("audio")
        val probe = type.isNullOrEmpty() ||
            type == "application/ogg" || type == "application/octet-stream" || type.startsWith("video/")
        if (!isAudioType && !probe) return ImportResult.NotAudio

        val dest = AdhanPlayer.customFile(app)
        val tmp = File(dest.parentFile, dest.name + ".tmp")
        try {
            var total = 0L
            var tooBig = false
            val input = cr.openInputStream(uri) ?: return ImportResult.Failed
            input.use { ins ->
                FileOutputStream(tmp).use { out ->
                    val buf = ByteArray(64 * 1024)
                    while (true) {
                        val n = ins.read(buf)
                        if (n < 0) break
                        total += n
                        if (total > AdhanPlayer.MAX_FILE_BYTES) {
                            tooBig = true
                            break
                        }
                        out.write(buf, 0, n)
                    }
                }
            }
            if (tooBig) {
                tmp.delete()
                return ImportResult.TooBig
            }
            if (total == 0L) {
                tmp.delete()
                return ImportResult.Failed
            }
            if (!isAudioType && !hasAudioTrack(tmp)) {
                tmp.delete()
                return ImportResult.NotAudio
            }
            // replace in one step: a failed move leaves the file saved before untouched (no delete-then-rename gap)
            java.nio.file.Files.move(tmp.toPath(), dest.toPath(), java.nio.file.StandardCopyOption.REPLACE_EXISTING)
        } catch (e: Exception) {
            tmp.delete()
            return ImportResult.Failed
        }

        val shown = name?.takeIf { it.isNotBlank() } ?: uri.lastPathSegment?.substringAfterLast('/') ?: ""
        return ImportResult.Saved(shown)
    }

    private fun hasAudioTrack(f: File): Boolean {
        val r = MediaMetadataRetriever()
        return try {
            r.setDataSource(f.absolutePath)
            r.extractMetadata(MediaMetadataRetriever.METADATA_KEY_HAS_AUDIO) == "yes"
        } catch (e: Exception) {
            false
        } finally {
            try { r.release() } catch (ignored: Exception) {}
        }
    }
}
