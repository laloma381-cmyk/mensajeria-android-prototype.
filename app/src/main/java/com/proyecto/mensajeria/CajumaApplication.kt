package com.proyecto.mensajeria

import android.app.Application
import android.content.Context
import android.util.Log

/**
 * Captura excepciones fatales y conserva el StackTrace para mostrarlo
 * al siguiente arranque de CAJUMA.
 */
fun installCajumaCrashHandler(context: Context) {
    val appContext = context.applicationContext
    val previous = Thread.getDefaultUncaughtExceptionHandler()
    Thread.setDefaultUncaughtExceptionHandler { thread, throwable ->
        val stackTrace = Log.getStackTraceString(throwable)
        runCatching {
            appContext.getSharedPreferences("cajuma_preferences", Context.MODE_PRIVATE)
                .edit()
                .putString("last_crash_log", "Hilo: ${thread.name}\n\n$stackTrace")
                .commit()
        }.onFailure { Log.e("CAJUMA_CRASH", "No se pudo guardar el StackTrace", it) }
        Log.e("CAJUMA_CRASH", "Excepción fatal en ${thread.name}", throwable)
        if (previous != null) {
            previous.uncaughtException(thread, throwable)
        } else {
            android.os.Process.killProcess(android.os.Process.myPid())
            kotlin.system.exitProcess(10)
        }
    }
}

class CajumaApplication : Application() {
    override fun onCreate() {
        super.onCreate()
        installCajumaCrashHandler(this)
    }
}
