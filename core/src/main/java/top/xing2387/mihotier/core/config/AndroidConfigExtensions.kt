package top.xing2387.mihotier.core.config

import android.app.ActivityManager
import android.content.Context
import android.net.Uri
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

/**
 * Android-specific extensions and compatibility overloads for the decoupled core-common repositories.
 */

// --- AppSettingsRepository ---
fun AppSettingsRepository.applyExcludeFromRecents(context: Context, exclude: Boolean = isExcludeFromRecents()) {
    try {
        val am = context.getSystemService(Context.ACTIVITY_SERVICE) as? ActivityManager
        am?.appTasks?.forEach { task ->
            task.setExcludeFromRecents(exclude)
        }
    } catch (_: Exception) {}
}

fun AppSettingsRepository.isShowSpeedNotification(context: Context): Boolean = isShowSpeedNotification()
fun AppSettingsRepository.setShowSpeedNotification(context: Context, show: Boolean) = setShowSpeedNotification(show)
fun AppSettingsRepository.isExcludeFromRecents(context: Context): Boolean = isExcludeFromRecents()
fun AppSettingsRepository.setExcludeFromRecents(context: Context, exclude: Boolean) {
    setExcludeFromRecents(exclude)
    applyExcludeFromRecents(context, exclude)
}

// --- NetworkSettingsRepository ---
fun NetworkSettingsRepository.load(context: Context): NetworkSettings = load()
fun NetworkSettingsRepository.save(context: Context, settings: NetworkSettings) = save(settings)

// --- MetaFeaturesSettingsRepository ---
fun MetaFeaturesSettingsRepository.load(context: Context): MetaFeaturesSettings = load()
fun MetaFeaturesSettingsRepository.save(context: Context, settings: MetaFeaturesSettings) = save(settings)

// --- OverrideSettingsRepository ---
fun OverrideSettingsRepository.load(context: Context): OverrideSettings = load()
fun OverrideSettingsRepository.save(context: Context, settings: OverrideSettings) = save(settings)

// --- ProfileRepository ---
fun ProfileRepository.init(context: Context) = init()
fun ProfileRepository.saveProfile(context: Context, profile: Profile, reloadIfActive: Boolean = true) =
    saveProfile(profile, reloadIfActive)
fun ProfileRepository.deleteProfile(context: Context, id: String) = deleteProfile(id)
fun ProfileRepository.setActiveProfile(context: Context, id: String) = setActiveProfile(id)

// --- EasyTierRepository ---
fun EasyTierRepository.init(context: Context) = init()
fun EasyTierRepository.selectProfile(context: Context, id: String) = selectProfile(id)
fun EasyTierRepository.createProfile(context: Context, name: String): EasyTierNetworkProfile = createProfile(name)
fun EasyTierRepository.updateProfile(context: Context, updated: EasyTierNetworkProfile) = updateProfile(updated)
fun EasyTierRepository.deleteProfile(context: Context, id: String): Boolean = deleteProfile(id)
fun EasyTierRepository.startNetwork(context: Context, profile: EasyTierNetworkProfile): Result<Unit> = startNetwork(profile)
fun EasyTierRepository.restartNetwork(context: Context, profile: EasyTierNetworkProfile): Result<Unit> = restartNetwork(profile)
fun EasyTierRepository.getBridgeRoutingInfo(context: Context): EasyTierBridgeRoutingInfo = getBridgeRoutingInfo()
fun EasyTierRepository.getStandaloneTunConfig(context: Context): EasyTierStandaloneTunConfig = getStandaloneTunConfig()

// --- ConfigManager ---
fun ConfigManager.getConfig(context: Context): String {
    val romSupported = top.xing2387.mihotier.core.util.RomFeatureDetector.isCloneProfileVpnSupported()
    val netSettings = NetworkSettingsRepository.load()
    val cloneUsers = if (romSupported) top.xing2387.mihotier.core.util.UserAppCatalog.detectCloneUserIds(context) else emptyList()
    val deferMain = romSupported && netSettings.enableMultiUserRouting && netSettings.accessControlMode != "Allow all apps"
    val uidMap = if (romSupported && netSettings.enableMultiUserRouting) {
        top.xing2387.mihotier.core.util.UserAppCatalog.collectAppUidMap(context)
    } else {
        emptyMap()
    }
    return generateOverriddenConfig(
        overrides = OverrideSettingsRepository.load(),
        allowMultiUserRouting = romSupported,
        appUidMap = uidMap,
        detectedCloneUserIds = cloneUsers,
        deferMainAccessControlToMihomo = deferMain
    )
}
fun ConfigManager.getConfiguredClashMode(context: Context): String = getConfiguredClashMode()
fun ConfigManager.generateOverriddenConfig(context: Context, overrides: OverrideSettings): String {
    val romSupported = top.xing2387.mihotier.core.util.RomFeatureDetector.isCloneProfileVpnSupported()
    val netSettings = NetworkSettingsRepository.load()
    val cloneUsers = if (romSupported) top.xing2387.mihotier.core.util.UserAppCatalog.detectCloneUserIds(context) else emptyList()
    val deferMain = romSupported && netSettings.enableMultiUserRouting && netSettings.accessControlMode != "Allow all apps"
    val uidMap = if (romSupported && netSettings.enableMultiUserRouting) {
        top.xing2387.mihotier.core.util.UserAppCatalog.collectAppUidMap(context)
    } else {
        emptyMap()
    }
    return generateOverriddenConfig(
        overrides = overrides,
        allowMultiUserRouting = romSupported,
        appUidMap = uidMap,
        detectedCloneUserIds = cloneUsers,
        deferMainAccessControlToMihomo = deferMain
    )
}
suspend fun ConfigManager.downloadAndSaveConfig(context: Context, urlString: String, profileId: String): Result<Unit> =
    downloadAndSaveConfig(urlString, profileId)
fun ConfigManager.saveConfigText(context: Context, configText: String, profileId: String) =
    saveConfigText(configText, profileId)

suspend fun ConfigManager.exportOverriddenConfigToUri(
    context: Context,
    uri: Uri,
    overrides: OverrideSettings
): Result<Int> {
    return withContext(Dispatchers.IO) {
        try {
            val yamlContent = generateOverriddenConfig(overrides)
            val bytes = yamlContent.toByteArray(Charsets.UTF_8)
            val outputStream = try {
                context.contentResolver.openOutputStream(uri, "wt")
            } catch (_: Exception) {
                context.contentResolver.openOutputStream(uri)
            }
            if (outputStream != null) {
                outputStream.use { out ->
                    out.write(bytes)
                    out.flush()
                }
                Result.success(bytes.size)
            } else {
                Result.failure(Exception("无法打开目标路径写入流"))
            }
        } catch (e: Exception) {
            Result.failure(e)
        }
    }
}

suspend fun ConfigManager.copyConfigFromUri(context: Context, uri: Uri, profileId: String): Result<Unit> {
    return withContext(Dispatchers.IO) {
        try {
            val inputStream = context.contentResolver.openInputStream(uri)
            if (inputStream != null) {
                val configText = inputStream.bufferedReader().use { it.readText() }
                val processedYaml = SubscriptionParser.parseOrConvert(configText)
                saveConfigText(processedYaml, profileId)
                Result.success(Unit)
            } else {
                Result.failure(Exception("Unable to open file URI"))
            }
        } catch (e: Exception) {
            Result.failure(e)
        }
    }
}
