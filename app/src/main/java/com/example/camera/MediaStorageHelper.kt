package com.example.camera

import android.content.ContentUris
import android.content.ContentValues
import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.media.MediaMetadataRetriever
import android.media.MediaScannerConnection
import android.net.Uri
import android.os.Build
import android.os.Environment
import android.provider.MediaStore
import android.util.Size
import com.example.model.CapturedMedia
import java.io.File
import java.io.FileOutputStream
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

object MediaStorageHelper {

  const val ALBUM_FOLDER = "MyCamera"
  val RELATIVE_MEDIA_PATH = "${Environment.DIRECTORY_DCIM}/$ALBUM_FOLDER"

  private fun timestampName(prefix: String, ext: String): String {
    val stamp = SimpleDateFormat("yyyyMMdd_HHmmss_SSS", Locale.US).format(Date())
    return "${prefix}_$stamp.$ext"
  }

  fun createPhotoContentValues(): ContentValues = ContentValues().apply {
    val name = timestampName("IMG", "jpg")
    put(MediaStore.MediaColumns.DISPLAY_NAME, name)
    put(MediaStore.MediaColumns.MIME_TYPE, "image/jpeg")
    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
      put(MediaStore.MediaColumns.RELATIVE_PATH, RELATIVE_MEDIA_PATH)
    } else {
      val dir = ensureLegacyFolder()
      val file = File(dir, name)
      @Suppress("DEPRECATION")
      put(MediaStore.MediaColumns.DATA, file.absolutePath)
    }
  }

  fun createVideoContentValues(): ContentValues = ContentValues().apply {
    val name = timestampName("VID", "mp4")
    put(MediaStore.MediaColumns.DISPLAY_NAME, name)
    put(MediaStore.MediaColumns.MIME_TYPE, "video/mp4")
    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
      put(MediaStore.MediaColumns.RELATIVE_PATH, RELATIVE_MEDIA_PATH)
    } else {
      val dir = ensureLegacyFolder()
      val file = File(dir, name)
      @Suppress("DEPRECATION")
      put(MediaStore.MediaColumns.DATA, file.absolutePath)
    }
  }

  fun saveJpegBytes(context: Context, jpegBytes: ByteArray): Uri? {
    return try {
      if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
        val resolver = context.contentResolver
        val values = createPhotoContentValues().apply {
          put(MediaStore.MediaColumns.IS_PENDING, 1)
        }
        val uri = resolver.insert(MediaStore.Images.Media.EXTERNAL_CONTENT_URI, values)
          ?: return null
        resolver.openOutputStream(uri)?.use { stream ->
          stream.write(jpegBytes)
          stream.flush()
        } ?: run {
          resolver.delete(uri, null, null)
          return null
        }
        val done = ContentValues().apply { put(MediaStore.MediaColumns.IS_PENDING, 0) }
        resolver.update(uri, done, null, null)
        uri
      } else {
        val dir = ensureLegacyFolder()
        val file = File(dir, timestampName("IMG", "jpg"))
        FileOutputStream(file).use { stream ->
          stream.write(jpegBytes)
          stream.flush()
        }
        MediaScannerConnection.scanFile(
          context,
          arrayOf(file.absolutePath),
          arrayOf("image/jpeg"),
          null,
        )
        Uri.fromFile(file)
      }
    } catch (_: Exception) {
      null
    }
  }

  fun ensureLegacyFolder(): File {
    @Suppress("DEPRECATION")
    val dcim = Environment.getExternalStoragePublicDirectory(Environment.DIRECTORY_DCIM)
    val folder = File(dcim, ALBUM_FOLDER)
    if (!folder.exists()) {
      folder.mkdirs()
    }
    return folder
  }

  /**
   * Queries recent photos and videos saved inside DCIM/MyCamera, newest first.
   */
  fun queryRecentMedia(context: Context, limit: Int = 60): List<CapturedMedia> {
    val resolver = context.contentResolver
    val items = mutableListOf<CapturedMedia>()

    // Query images
    runCatching {
      val projection = arrayOf(
        MediaStore.Images.Media._ID,
        MediaStore.Images.Media.DISPLAY_NAME,
        MediaStore.Images.Media.MIME_TYPE,
        MediaStore.Images.Media.DATE_ADDED,
      )
      val selection: String
      val args: Array<String>
      if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
        selection = "${MediaStore.MediaColumns.RELATIVE_PATH} LIKE ?"
        args = arrayOf("%$ALBUM_FOLDER%")
      } else {
        @Suppress("DEPRECATION")
        selection = "${MediaStore.MediaColumns.DATA} LIKE ?"
        args = arrayOf("%/DCIM/$ALBUM_FOLDER/%")
      }
      resolver.query(
        MediaStore.Images.Media.EXTERNAL_CONTENT_URI,
        projection,
        selection,
        args,
        "${MediaStore.Images.Media.DATE_ADDED} DESC",
      )?.use { cursor ->
        val idCol = cursor.getColumnIndexOrThrow(MediaStore.Images.Media._ID)
        val nameCol = cursor.getColumnIndexOrThrow(MediaStore.Images.Media.DISPLAY_NAME)
        val mimeCol = cursor.getColumnIndexOrThrow(MediaStore.Images.Media.MIME_TYPE)
        val dateCol = cursor.getColumnIndexOrThrow(MediaStore.Images.Media.DATE_ADDED)
        var count = 0
        while (cursor.moveToNext() && count < limit) {
          val id = cursor.getLong(idCol)
          val uri = ContentUris.withAppendedId(MediaStore.Images.Media.EXTERNAL_CONTENT_URI, id)
          items.add(
            CapturedMedia(
              uri = uri,
              displayName = cursor.getString(nameCol) ?: "Photo",
              mimeType = cursor.getString(mimeCol) ?: "image/jpeg",
              isVideo = false,
              dateAddedMillis = cursor.getLong(dateCol) * 1000L,
            )
          )
          count++
        }
      }
    }

    // Query videos
    runCatching {
      val projection = arrayOf(
        MediaStore.Video.Media._ID,
        MediaStore.Video.Media.DISPLAY_NAME,
        MediaStore.Video.Media.MIME_TYPE,
        MediaStore.Video.Media.DATE_ADDED,
        MediaStore.Video.Media.DURATION,
      )
      val selection: String
      val args: Array<String>
      if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
        selection = "${MediaStore.MediaColumns.RELATIVE_PATH} LIKE ?"
        args = arrayOf("%$ALBUM_FOLDER%")
      } else {
        @Suppress("DEPRECATION")
        selection = "${MediaStore.MediaColumns.DATA} LIKE ?"
        args = arrayOf("%/DCIM/$ALBUM_FOLDER/%")
      }
      resolver.query(
        MediaStore.Video.Media.EXTERNAL_CONTENT_URI,
        projection,
        selection,
        args,
        "${MediaStore.Video.Media.DATE_ADDED} DESC",
      )?.use { cursor ->
        val idCol = cursor.getColumnIndexOrThrow(MediaStore.Video.Media._ID)
        val nameCol = cursor.getColumnIndexOrThrow(MediaStore.Video.Media.DISPLAY_NAME)
        val mimeCol = cursor.getColumnIndexOrThrow(MediaStore.Video.Media.MIME_TYPE)
        val dateCol = cursor.getColumnIndexOrThrow(MediaStore.Video.Media.DATE_ADDED)
        val durCol = cursor.getColumnIndexOrThrow(MediaStore.Video.Media.DURATION)
        var count = 0
        while (cursor.moveToNext() && count < limit) {
          val id = cursor.getLong(idCol)
          val uri = ContentUris.withAppendedId(MediaStore.Video.Media.EXTERNAL_CONTENT_URI, id)
          items.add(
            CapturedMedia(
              uri = uri,
              displayName = cursor.getString(nameCol) ?: "Video",
              mimeType = cursor.getString(mimeCol) ?: "video/mp4",
              isVideo = true,
              dateAddedMillis = cursor.getLong(dateCol) * 1000L,
              durationMillis = cursor.getLong(durCol),
            )
          )
          count++
        }
      }
    }

    return items.sortedByDescending { it.dateAddedMillis }.take(limit)
  }

  fun loadThumbnail(context: Context, media: CapturedMedia, sizePx: Int = 220): Bitmap? {
    return runCatching {
      if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
        context.contentResolver.loadThumbnail(media.uri, Size(sizePx, sizePx), null)
      } else if (media.isVideo) {
        val retriever = MediaMetadataRetriever()
        try {
          retriever.setDataSource(context, media.uri)
          retriever.getFrameAtTime(0, MediaMetadataRetriever.OPTION_CLOSEST_SYNC)
        } finally {
          retriever.release()
        }
      } else {
        decodeSampledBitmap(context, media.uri, sizePx)
      }
    }.getOrNull()
  }

  fun loadFullImage(context: Context, uri: Uri, maxDimen: Int = 1800): Bitmap? {
    return runCatching {
      decodeSampledBitmap(context, uri, maxDimen)
    }.getOrNull()
  }

  private fun decodeSampledBitmap(context: Context, uri: Uri, targetMax: Int): Bitmap? {
    val resolver = context.contentResolver
    val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
    resolver.openInputStream(uri)?.use { BitmapFactory.decodeStream(it, null, bounds) }
    if (bounds.outWidth <= 0 || bounds.outHeight <= 0) return null

    var sample = 1
    while (bounds.outWidth / sample > targetMax || bounds.outHeight / sample > targetMax) {
      sample *= 2
    }
    val opts = BitmapFactory.Options().apply {
      inSampleSize = sample
      inPreferredConfig = Bitmap.Config.ARGB_8888
    }
    val raw = resolver.openInputStream(uri)?.use { BitmapFactory.decodeStream(it, null, opts) }
      ?: return null

    // Apply EXIF rotation so viewer always displays upright
    val rotation = readExifRotation(context, uri)
    if (rotation == 0) return raw
    val matrix = android.graphics.Matrix().apply { postRotate(rotation.toFloat()) }
    return try {
      val rotated = Bitmap.createBitmap(raw, 0, 0, raw.width, raw.height, matrix, true)
      if (rotated != raw) raw.recycle()
      rotated
    } catch (_: OutOfMemoryError) {
      raw
    }
  }

  fun readExifRotation(context: Context, uri: Uri): Int {
    return runCatching {
      context.contentResolver.openInputStream(uri)?.use { stream ->
        val exif = android.media.ExifInterface(stream)
        when (exif.getAttributeInt(
          android.media.ExifInterface.TAG_ORIENTATION,
          android.media.ExifInterface.ORIENTATION_NORMAL,
        )) {
          android.media.ExifInterface.ORIENTATION_ROTATE_90 -> 90
          android.media.ExifInterface.ORIENTATION_ROTATE_180 -> 180
          android.media.ExifInterface.ORIENTATION_ROTATE_270 -> 270
          else -> 0
        }
      } ?: 0
    }.getOrDefault(0)
  }

  fun readExifTransform(file: File): Pair<Int, Boolean> {
    return runCatching {
      val exif = android.media.ExifInterface(file.absolutePath)
      when (exif.getAttributeInt(
        android.media.ExifInterface.TAG_ORIENTATION,
        android.media.ExifInterface.ORIENTATION_NORMAL,
      )) {
        android.media.ExifInterface.ORIENTATION_ROTATE_90 -> 90 to false
        android.media.ExifInterface.ORIENTATION_ROTATE_180 -> 180 to false
        android.media.ExifInterface.ORIENTATION_ROTATE_270 -> 270 to false
        android.media.ExifInterface.ORIENTATION_FLIP_HORIZONTAL -> 0 to true
        android.media.ExifInterface.ORIENTATION_FLIP_VERTICAL -> 180 to true
        android.media.ExifInterface.ORIENTATION_TRANSPOSE -> 90 to true
        android.media.ExifInterface.ORIENTATION_TRANSVERSE -> 270 to true
        else -> 0 to false
      }
    }.getOrDefault(0 to false)
  }

  fun deleteMedia(context: Context, media: CapturedMedia): Boolean {
    return runCatching {
      context.contentResolver.delete(media.uri, null, null) > 0
    }.getOrDefault(false)
  }
}
