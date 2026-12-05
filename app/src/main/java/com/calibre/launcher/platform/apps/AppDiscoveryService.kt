package com.calibre.launcher.platform.apps

import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.content.pm.LauncherApps
import android.content.pm.ShortcutInfo
import android.net.Uri
import android.os.Process
import android.os.UserHandle
import android.os.UserManager
import android.provider.Settings
import com.calibre.launcher.data.db.AppDao
import com.calibre.launcher.data.db.AppEntity
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch

data class AppShortcutItem(
    val id: String,
    val shortLabel: String,
    val shortcutInfo: ShortcutInfo
)

class AppDiscoveryService(
    private val context: Context,
    private val appDao: AppDao,
    private val scope: CoroutineScope
) {
    private val launcherApps = context.getSystemService(Context.LAUNCHER_APPS_SERVICE) as LauncherApps
    private val userManager = context.getSystemService(Context.USER_SERVICE) as UserManager
    private val primaryUser: UserHandle = Process.myUserHandle()

    private val callback = object : LauncherApps.Callback() {
        override fun onPackageRemoved(packageName: String, user: UserHandle) = refreshInstalledApps()
        override fun onPackageAdded(packageName: String, user: UserHandle) = refreshInstalledApps()
        override fun onPackageChanged(packageName: String, user: UserHandle) = refreshInstalledApps()
        override fun onPackagesAvailable(packageNames: Array<out String>, user: UserHandle, replacing: Boolean) =
            refreshInstalledApps()

        override fun onPackagesUnavailable(packageNames: Array<out String>, user: UserHandle, replacing: Boolean) =
            refreshInstalledApps()
    }

    fun startObserving() {
        runCatching { launcherApps.registerCallback(callback) }
        refreshInstalledApps()
    }

    fun stopObserving() {
        runCatching { launcherApps.unregisterCallback(callback) }
    }

    fun refreshInstalledApps() {
        scope.launch(Dispatchers.IO) {
            val existingByKey = appDao.getAllApps().associateBy { it.componentKey }
            val discovered = mutableListOf<AppEntity>()
            val profiles = runCatching { userManager.userProfiles }.getOrDefault(listOf(primaryUser))

            for (profile in profiles) {
                val serial = userManager.getSerialNumberForUser(profile)
                val isWork = profile != primaryUser
                val activities = runCatching { launcherApps.getActivityList(null, profile) }
                    .getOrDefault(emptyList())

                for (info in activities) {
                    val pkg = info.applicationInfo.packageName
                    // Exclude Calibre itself from the app list
                    if (pkg == context.packageName) continue
                    val cls = info.componentName.className
                    val key = "$pkg/$cls#$serial"
                    val prev = existingByKey[key]
                    discovered += AppEntity(
                        componentKey = key,
                        packageName = pkg,
                        activityName = cls,
                        userSerial = serial,
                        isWorkProfile = isWork,
                        systemLabel = info.label.toString(),
                        customAlias = prev?.customAlias,
                        isHidden = prev?.isHidden ?: false,
                        launchCount = prev?.launchCount ?: 0,
                        lastLaunchedAt = prev?.lastLaunchedAt ?: 0L,
                        overrideColorHex = prev?.overrideColorHex,
                        overrideScale = prev?.overrideScale,
                        overrideCase = prev?.overrideCase,
                        overrideFontId = prev?.overrideFontId
                    )
                }
            }

            if (discovered.isEmpty()) {
                // OEM fallback via PackageManager for primary user
                val pm = context.packageManager
                val mainIntent = Intent(Intent.ACTION_MAIN).addCategory(Intent.CATEGORY_LAUNCHER)
                val resolved = runCatching { pm.queryIntentActivities(mainIntent, 0) }.getOrDefault(emptyList())
                val primarySerial = userManager.getSerialNumberForUser(primaryUser)
                for (ri in resolved) {
                    val pkg = ri.activityInfo.packageName
                    if (pkg == context.packageName) continue
                    val cls = ri.activityInfo.name
                    val key = "$pkg/$cls#$primarySerial"
                    val prev = existingByKey[key]
                    discovered += AppEntity(
                        componentKey = key,
                        packageName = pkg,
                        activityName = cls,
                        userSerial = primarySerial,
                        isWorkProfile = false,
                        systemLabel = ri.loadLabel(pm).toString(),
                        customAlias = prev?.customAlias,
                        isHidden = prev?.isHidden ?: false,
                        launchCount = prev?.launchCount ?: 0,
                        lastLaunchedAt = prev?.lastLaunchedAt ?: 0L,
                        overrideColorHex = prev?.overrideColorHex,
                        overrideScale = prev?.overrideScale,
                        overrideCase = prev?.overrideCase,
                        overrideFontId = prev?.overrideFontId
                    )
                }
            }

            if (discovered.isNotEmpty()) {
                appDao.upsertAll(discovered)
                appDao.deleteMissing(discovered.map { it.componentKey })
            }
        }
    }

    fun launchApp(app: AppEntity): Boolean {
        val userHandle = userManager.getUserForSerialNumber(app.userSerial) ?: primaryUser
        val component = ComponentName(app.packageName, app.activityName)
        return runCatching {
            launcherApps.startMainActivity(component, userHandle, null, null)
            scope.launch(Dispatchers.IO) {
                appDao.recordLaunch(app.componentKey, System.currentTimeMillis())
            }
            true
        }.getOrDefault(false)
    }

    fun getAppShortcuts(app: AppEntity): List<AppShortcutItem> {
        if (!launcherApps.hasShortcutHostPermission()) return emptyList()
        val userHandle = userManager.getUserForSerialNumber(app.userSerial) ?: primaryUser
        val query = LauncherApps.ShortcutQuery().apply {
            setPackage(app.packageName)
            setQueryFlags(
                LauncherApps.ShortcutQuery.FLAG_MATCH_DYNAMIC or
                    LauncherApps.ShortcutQuery.FLAG_MATCH_MANIFEST or
                    LauncherApps.ShortcutQuery.FLAG_MATCH_PINNED
            )
        }
        return runCatching {
            launcherApps.getShortcuts(query, userHandle)
                ?.take(4)
                ?.map { info ->
                    AppShortcutItem(
                        id = info.id,
                        shortLabel = (info.shortLabel ?: info.longLabel ?: info.id).toString(),
                        shortcutInfo = info
                    )
                }
                .orEmpty()
        }.getOrDefault(emptyList())
    }

    fun launchShortcut(shortcut: ShortcutInfo) {
        runCatching {
            launcherApps.startShortcut(shortcut, null, null)
        }
    }

    fun openAppInfo(app: AppEntity) {
        val intent = Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS).apply {
            data = Uri.fromParts("package", app.packageName, null)
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        }
        runCatching { context.startActivity(intent) }
    }

    fun requestUninstall(app: AppEntity) {
        val intent = Intent(Intent.ACTION_DELETE).apply {
            data = Uri.fromParts("package", app.packageName, null)
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        }
        runCatching { context.startActivity(intent) }
    }
}
