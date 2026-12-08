package com.example.utils

import android.content.ContentValues
import android.content.Context
import android.content.Intent
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.os.Build
import android.os.Environment
import android.provider.MediaStore
import androidx.core.content.FileProvider
import com.example.data.model.ProjectFile
import java.io.File
import java.io.FileOutputStream
import java.util.zip.ZipEntry
import java.util.zip.ZipOutputStream

object ZipExporter {

    fun exportProjectZipAndShare(
        context: Context,
        projectName: String,
        files: List<ProjectFile>,
        readmeContent: String? = null
    ): Result<File> {
        return try {
            val exportDir = File(context.cacheDir, "exports").apply { mkdirs() }
            val safeName = projectName.replace(Regex("[^a-zA-Z0-9._-]"), "_").ifBlank { "nexora_project" }
            val zipFile = File(exportDir, "${safeName}.zip")

            ZipOutputStream(FileOutputStream(zipFile)).use { zos ->
                val seenPaths = mutableSetOf<String>()
                files.forEach { file ->
                    val entryPath = file.path.trimStart('/').ifBlank { "file_${file.id}.txt" }
                    if (seenPaths.add(entryPath)) {
                        zos.putNextEntry(ZipEntry(entryPath))
                        zos.write(file.content.toByteArray(Charsets.UTF_8))
                        zos.closeEntry()
                    }
                }
                if (!readmeContent.isNullOrBlank() && seenPaths.add("README.md")) {
                    zos.putNextEntry(ZipEntry("README.md"))
                    zos.write(readmeContent.toByteArray(Charsets.UTF_8))
                    zos.closeEntry()
                }
            }

            shareFile(context, zipFile, "application/zip", "Export $projectName")
            Result.success(zipFile)
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    fun exportTextAndShare(
        context: Context,
        fileName: String,
        content: String,
        mimeType: String = "text/markdown"
    ): Result<File> {
        return try {
            val exportDir = File(context.cacheDir, "exports").apply { mkdirs() }
            val outFile = File(exportDir, fileName)
            outFile.writeText(content, Charsets.UTF_8)
            shareFile(context, outFile, mimeType, "Share $fileName")
            Result.success(outFile)
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    fun saveBitmapLocally(context: Context, bitmap: Bitmap, fileName: String): String {
        val dir = File(context.filesDir, "generated_images").apply { mkdirs() }
        val file = File(dir, fileName)
        FileOutputStream(file).use { out ->
            bitmap.compress(Bitmap.CompressFormat.PNG, 100, out)
        }
        return fileName
    }

    fun loadLocalBitmap(context: Context, fileName: String?): Bitmap? {
        if (fileName.isNullOrBlank()) return null
        val file = File(File(context.filesDir, "generated_images"), fileName)
        if (!file.exists()) return null
        return BitmapFactory.decodeFile(file.absolutePath)
    }

    fun saveBitmapToGallery(context: Context, bitmap: Bitmap, title: String): Result<String> {
        return try {
            val safeTitle = title.replace(Regex("[^a-zA-Z0-9_-]"), "_").take(40).ifBlank { "nexora_art" }
            val values = ContentValues().apply {
                put(MediaStore.Images.Media.DISPLAY_NAME, "${safeTitle}_${System.currentTimeMillis()}.png")
                put(MediaStore.Images.Media.MIME_TYPE, "image/png")
                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                    put(MediaStore.Images.Media.RELATIVE_PATH, Environment.DIRECTORY_PICTURES + "/NexoraAI")
                    put(MediaStore.Images.Media.IS_PENDING, 1)
                }
            }
            val resolver = context.contentResolver
            val uri = resolver.insert(MediaStore.Images.Media.EXTERNAL_CONTENT_URI, values)
                ?: return Result.failure(IllegalStateException("MediaStore insert failed"))
            resolver.openOutputStream(uri)?.use { out ->
                bitmap.compress(Bitmap.CompressFormat.PNG, 100, out)
            }
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                values.clear()
                values.put(MediaStore.Images.Media.IS_PENDING, 0)
                resolver.update(uri, values, null, null)
            }
            Result.success("Saved to Pictures/NexoraAI")
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    private fun shareFile(context: Context, file: File, mimeType: String, chooserTitle: String) {
        val authority = "${context.packageName}.fileprovider"
        val uri = FileProvider.getUriForFile(context, authority, file)
        val intent = Intent(Intent.ACTION_SEND).apply {
            type = mimeType
            putExtra(Intent.EXTRA_STREAM, uri)
            addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
        }
        val chooser = Intent.createChooser(intent, chooserTitle).apply {
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        }
        context.startActivity(chooser)
    }
}
