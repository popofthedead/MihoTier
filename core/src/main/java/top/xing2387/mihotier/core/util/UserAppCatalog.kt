package top.xing2387.mihotier.core.util

import android.content.Context
import android.content.pm.ApplicationInfo
import android.content.pm.LauncherApps
import android.content.pm.PackageManager
import android.graphics.Bitmap
import android.graphics.drawable.Drawable
import android.os.Build
import android.os.Process
import android.os.UserHandle
import android.os.UserManager
import androidx.core.graphics.drawable.toBitmap
import top.xing2387.mihotier.core.config.UserSelectionKey

data class ManagedAppInfo(
    val selectionKey: String,
    val userId: Int,
    val packageName: String,
    val uid: Int,
    val name: String,
    val isSystemApp: Boolean,
    val firstInstallTime: Long,
    val lastUpdateTime: Long
)

/**
 * Shared helper for discovering clone profile users, enumerating apps across User 0
 * and clone profiles, and resolving per-user Linux UIDs for Mihomo rules.
 */
object UserAppCatalog {

    private val USER_HANDLE_ID_REGEX = Regex("""(\d+)""")

    fun getUserId(handle: UserHandle): Int {
        return USER_HANDLE_ID_REGEX.find(handle.toString())?.groupValues?.get(1)?.toIntOrNull()
            ?: handle.hashCode().coerceAtLeast(0)
    }

    fun detectCloneUserIds(context: Context): List<Int> {
        val um = context.getSystemService(Context.USER_SERVICE) as? UserManager ?: return emptyList()
        val myHandle = Process.myUserHandle()
        return um.userProfiles
            .asSequence()
            .filter { it != myHandle }
            .map { getUserId(it) }
            .filter { it > 0 }
            .distinct()
            .sorted()
            .toList()
    }

    fun findUserHandle(context: Context, userId: Int): UserHandle? {
        if (userId <= 0) return Process.myUserHandle()
        val um = context.getSystemService(Context.USER_SERVICE) as? UserManager ?: return null
        return um.userProfiles.firstOrNull { getUserId(it) == userId }
    }

    /**
     * Collects {selectionKey -> linuxUid} for both main user apps ("pkg")
     * and clone profile apps ("u10:pkg").
     */
    fun collectAppUidMap(context: Context): Map<String, Int> {
        val result = LinkedHashMap<String, Int>()
        val pm = context.packageManager
        try {
            for (pkg in pm.getInstalledPackages(0)) {
                val uid = pkg.applicationInfo?.uid ?: continue
                if (uid > 0) {
                    result[pkg.packageName] = uid
                }
            }
        } catch (_: Exception) {}

        val um = context.getSystemService(Context.USER_SERVICE) as? UserManager ?: return result
        val launcherApps = context.getSystemService(Context.LAUNCHER_APPS_SERVICE) as? LauncherApps ?: return result
        val myHandle = Process.myUserHandle()

        for (handle in um.userProfiles) {
            if (handle == myHandle) continue
            val userId = getUserId(handle)
            if (userId <= 0) continue
            try {
                for (activity in launcherApps.getActivityList(null, handle)) {
                    val appInfo = activity.applicationInfo ?: continue
                    val pkgName = appInfo.packageName ?: continue
                    val key = UserSelectionKey.makeKey(userId, pkgName)
                    if (!result.containsKey(key) && appInfo.uid > 0) {
                        result[key] = appInfo.uid
                    }
                }
            } catch (_: Exception) {}
        }
        return result
    }

    /**
     * Loads apps from User 0 and (when [includeCloneUsers] is true) attached clone profiles.
     */
    fun loadAllUserApps(context: Context, includeCloneUsers: Boolean = true): List<ManagedAppInfo> {
        val selfPackage = context.packageName
        val pm = context.packageManager
        val list = mutableListOf<ManagedAppInfo>()

        val installed = try {
            pm.getInstalledPackages(0)
        } catch (_: Exception) {
            emptyList()
        }

        for (pkg in installed) {
            if (pkg.packageName == selfPackage) continue
            val appInfo = pkg.applicationInfo ?: continue
            val label = try {
                appInfo.loadLabel(pm).toString().ifBlank { pkg.packageName }
            } catch (_: Exception) {
                pkg.packageName
            }
            val isSystem = (appInfo.flags and ApplicationInfo.FLAG_SYSTEM) != 0
            list.add(
                ManagedAppInfo(
                    selectionKey = pkg.packageName,
                    userId = 0,
                    packageName = pkg.packageName,
                    uid = appInfo.uid,
                    name = label,
                    isSystemApp = isSystem,
                    firstInstallTime = pkg.firstInstallTime,
                    lastUpdateTime = pkg.lastUpdateTime
                )
            )
        }

        if (!includeCloneUsers) {
            return list
        }

        val um = context.getSystemService(Context.USER_SERVICE) as? UserManager
        val launcherApps = context.getSystemService(Context.LAUNCHER_APPS_SERVICE) as? LauncherApps
        val myHandle = Process.myUserHandle()
        if (um != null && launcherApps != null) {
            for (handle in um.userProfiles) {
                if (handle == myHandle) continue
                val userId = getUserId(handle)
                if (userId <= 0) continue
                val seenPkgs = HashSet<String>()
                val activities = try {
                    launcherApps.getActivityList(null, handle)
                } catch (_: Exception) {
                    emptyList()
                }
                for (activity in activities) {
                    val appInfo = activity.applicationInfo ?: continue
                    val pkgName = appInfo.packageName ?: continue
                    if (pkgName == selfPackage || !seenPkgs.add(pkgName)) continue
                    val label = activity.label?.toString()?.ifBlank { pkgName } ?: pkgName
                    val isSystem = (appInfo.flags and ApplicationInfo.FLAG_SYSTEM) != 0
                    val installTime = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
                        activity.firstInstallTime
                    } else {
                        0L
                    }
                    list.add(
                        ManagedAppInfo(
                            selectionKey = UserSelectionKey.makeKey(userId, pkgName),
                            userId = userId,
                            packageName = pkgName,
                            uid = appInfo.uid,
                            name = label,
                            isSystemApp = isSystem,
                            firstInstallTime = installTime,
                            lastUpdateTime = installTime
                        )
                    )
                }
            }
        }

        return list
    }

    fun loadAppIconBitmap(context: Context, packageName: String, userId: Int): Bitmap? {
        return try {
            val drawable: Drawable = if (userId <= 0) {
                context.packageManager.getApplicationIcon(packageName)
            } else {
                val launcherApps = context.getSystemService(Context.LAUNCHER_APPS_SERVICE) as? LauncherApps
                val handle = findUserHandle(context, userId)
                val activity = if (launcherApps != null && handle != null) {
                    launcherApps.getActivityList(packageName, handle).firstOrNull()
                } else {
                    null
                }
                activity?.getIcon(0) ?: context.packageManager.getApplicationIcon(packageName)
            }
            drawable.toBitmap(width = 120, height = 120, config = Bitmap.Config.ARGB_8888)
        } catch (_: Exception) {
            null
        }
    }
}
