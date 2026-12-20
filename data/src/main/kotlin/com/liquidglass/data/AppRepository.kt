package com.liquidglass.data

import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.content.pm.ResolveInfo
import android.os.Build
import com.liquidglass.core.AppEntry
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

class AppRepository(
    context: Context,
    private val dispatcher: CoroutineDispatcher = Dispatchers.IO,
) {

    private val packageManager = context.applicationContext.packageManager

    suspend fun loadLaunchableApps(): List<AppEntry> = withContext(dispatcher) {
        val intent = Intent(Intent.ACTION_MAIN).addCategory(Intent.CATEGORY_LAUNCHER)
        val resolved: List<ResolveInfo> = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            packageManager.queryIntentActivities(intent, PackageManager.ResolveInfoFlags.of(0L))
        } else {
            @Suppress("DEPRECATION")
            packageManager.queryIntentActivities(intent, 0)
        }
        resolved
            .filter { it.activityInfo != null }
            .distinctBy { it.activityInfo.packageName }
            .map { info ->
                val pkg = info.activityInfo.packageName
                AppEntry(
                    packageName = pkg,
                    activityName = info.activityInfo.name,
                    label = info.loadLabel(packageManager)?.toString() ?: pkg,
                    lastUpdateTime = lastUpdate(pkg),
                )
            }
            .sortedWith(compareBy(String.CASE_INSENSITIVE_ORDER) { it.label })
    }

    private fun lastUpdate(packageName: String): Long = try {
        packageManager.getPackageInfo(packageName, 0).lastUpdateTime
    } catch (e: Exception) {
        0L
    }
}
