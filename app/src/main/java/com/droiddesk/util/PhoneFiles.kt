package com.droiddesk.util

import android.content.ContentUris
import android.content.ContentValues
import android.content.Context
import android.net.Uri
import android.os.Build
import android.os.Environment
import android.provider.MediaStore
import java.io.File

object PhoneFiles {

    data class FileEntry(
        val name: String,
        val size: Long,
        val mime: String?,
        val uri: String,
        val dateModified: Long
    )

    private fun collections(): List<Uri> {
        val list = mutableListOf<Uri>()
        list += MediaStore.Images.Media.EXTERNAL_CONTENT_URI
        list += MediaStore.Video.Media.EXTERNAL_CONTENT_URI
        list += MediaStore.Audio.Media.EXTERNAL_CONTENT_URI
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            list += MediaStore.Downloads.getContentUri(MediaStore.VOLUME_EXTERNAL)
        } else {
            @Suppress("DEPRECATION")
            list += MediaStore.Files.getContentUri("external")
        }
        return list
    }

    fun list(context: Context, limit: Int = 500): List<FileEntry> {
        val cr = context.contentResolver
        val projection = arrayOf(
            MediaStore.MediaColumns._ID,
            MediaStore.MediaColumns.DISPLAY_NAME,
            MediaStore.MediaColumns.SIZE,
            MediaStore.MediaColumns.MIME_TYPE,
            MediaStore.MediaColumns.DATE_MODIFIED
        )
        val seen = mutableSetOf<String>()
        val result = mutableListOf<FileEntry>()
        for (collection in collections()) {
            try {
                cr.query(
                    collection,
                    projection,
                    null,
                    null,
                    "${MediaStore.MediaColumns.DATE_MODIFIED} DESC"
                )?.use { cursor ->
                    val idIdx = cursor.getColumnIndexOrThrow(MediaStore.MediaColumns._ID)
                    val nameIdx = cursor.getColumnIndexOrThrow(MediaStore.MediaColumns.DISPLAY_NAME)
                    val sizeIdx = cursor.getColumnIndexOrThrow(MediaStore.MediaColumns.SIZE)
                    val mimeIdx = cursor.getColumnIndexOrThrow(MediaStore.MediaColumns.MIME_TYPE)
                    val dateIdx = cursor.getColumnIndexOrThrow(MediaStore.MediaColumns.DATE_MODIFIED)
                    while (cursor.moveToNext() && result.size < limit * 4) {
                        val id = cursor.getLong(idIdx)
                        val uri = ContentUris.withAppendedId(collection, id)
                        if (!seen.add(uri.toString())) continue
                        result.add(
                            FileEntry(
                                name = cursor.getString(nameIdx) ?: "fichier",
                                size = cursor.getLong(sizeIdx),
                                mime = cursor.getString(mimeIdx),
                                uri = uri.toString(),
                                dateModified = cursor.getLong(dateIdx)
                            )
                        )
                    }
                }
            } catch (_: Exception) {
            }
            if (result.size >= limit * 4) break
        }
        return result.sortedByDescending { it.dateModified }.take(limit)
    }

    fun upload(context: Context, name: String, bytes: ByteArray): String? {
        val cr = context.contentResolver
        return if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            try {
                val values = ContentValues().apply {
                    put(MediaStore.Downloads.DISPLAY_NAME, name)
                    put(MediaStore.Downloads.MIME_TYPE, guessMime(name))
                    put(MediaStore.Downloads.RELATIVE_PATH, Environment.DIRECTORY_DOWNLOADS)
                    put(MediaStore.Downloads.IS_PENDING, 1)
                }
                val uri = cr.insert(MediaStore.Downloads.getContentUri(MediaStore.VOLUME_EXTERNAL), values)
                    ?: return null
                cr.openOutputStream(uri)?.use { it.write(bytes) }
                val done = ContentValues().apply { put(MediaStore.Downloads.IS_PENDING, 0) }
                cr.update(uri, done, null, null)
                uri.toString()
            } catch (_: Exception) {
                null
            }
        } else {
            try {
                @Suppress("DEPRECATION")
                val dir = Environment.getExternalStoragePublicDirectory(Environment.DIRECTORY_DOWNLOADS)
                dir.mkdirs()
                val file = File(dir, name)
                file.writeBytes(bytes)
                Uri.fromFile(file).toString()
            } catch (_: Exception) {
                null
            }
        }
    }

    private fun guessMime(name: String): String {
        val ext = name.substringAfterLast('.', "").lowercase()
        return when (ext) {
            "jpg", "jpeg" -> "image/jpeg"
            "png" -> "image/png"
            "gif" -> "image/gif"
            "webp" -> "image/webp"
            "mp4" -> "video/mp4"
            "mkv" -> "video/x-matroska"
            "mp3" -> "audio/mpeg"
            "pdf" -> "application/pdf"
            "txt" -> "text/plain"
            "zip" -> "application/zip"
            else -> "application/octet-stream"
        }
    }
}
