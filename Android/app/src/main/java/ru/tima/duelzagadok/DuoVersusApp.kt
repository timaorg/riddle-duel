package ru.tima.duelzagadok

import android.app.Application
import android.content.ContentValues
import android.content.Context
import android.os.Build
import android.os.Environment
import android.provider.MediaStore
import java.io.File
import java.io.PrintWriter
import java.io.StringWriter
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

class DuoVersusApp : Application() {
    override fun onCreate() {
        super.onCreate()
        val previous = Thread.getDefaultUncaughtExceptionHandler()
        Thread.setDefaultUncaughtExceptionHandler { thread, error ->
            // Не даём обработчику упасть самому и обязательно передаём ошибку дальше,
            // чтобы системный диалог «Приложение остановлено» остался как обычно.
            try {
                saveCrashReport(this, thread, error)
            } catch (_: Throwable) {
            }
            previous?.uncaughtException(thread, error)
        }
    }

    private fun saveCrashReport(context: Context, thread: Thread, error: Throwable) {
        val trace = StringWriter().also { sw ->
            PrintWriter(sw).use { pw -> error.printStackTrace(pw) }
        }.toString()
        val time = SimpleDateFormat("yyyy-MM-dd HH:mm:ss", Locale.US).format(Date())
        val text = buildString {
            append("DuoVersus crash\n")
            append("time: ").append(time).append('\n')
            append("version: ").append(BuildConfig.VERSION_NAME).append(" (").append(BuildConfig.VERSION_CODE).append(")\n")
            append("device: ").append(Build.MANUFACTURER).append(' ').append(Build.MODEL)
            append(" Android ").append(Build.VERSION.RELEASE).append('\n')
            append("thread: ").append(thread.name).append('\n')
            append("exception: ").append(error.javaClass.name).append(": ").append(error.message).append("\n\n")
            append(trace)
        }
        val fileName = "duoversus_crash.txt"
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            try {
                val values = ContentValues().apply {
                    put(MediaStore.MediaColumns.DISPLAY_NAME, fileName)
                    put(MediaStore.MediaColumns.MIME_TYPE, "text/plain")
                    put(MediaStore.MediaColumns.RELATIVE_PATH, Environment.DIRECTORY_DOWNLOADS)
                }
                val resolver = context.contentResolver
                val uri = resolver.insert(MediaStore.Downloads.EXTERNAL_CONTENT_URI, values)
                if (uri != null) {
                    resolver.openOutputStream(uri)?.use { it.write(text.toByteArray()) }
                    return
                }
            } catch (_: Throwable) {
            }
        }
        try {
            val dir = context.getExternalFilesDir(null) ?: context.filesDir
            File(dir, fileName).writeText(text)
        } catch (_: Throwable) {
        }
    }
}
