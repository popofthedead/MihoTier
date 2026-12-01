package top.xing2387.mihotier.core.util

/**
 * Detects custom ROM capabilities exposed via read-only system properties.
 */
object RomFeatureDetector {
    const val PROP_CLONE_PROFILE_VPN = "ro.top.xing2387.vpn.clone_profile"

    fun getSystemProperty(key: String, defaultValue: String = ""): String {
        return try {
            val spClass = Class.forName("android.os.SystemProperties")
            val getMethod = spClass.getMethod("get", String::class.java, String::class.java)
            (getMethod.invoke(null, key, defaultValue) as? String) ?: defaultValue
        } catch (_: Exception) {
            defaultValue
        }
    }

    fun isCloneProfileVpnSupported(): Boolean {
        val value = getSystemProperty(PROP_CLONE_PROFILE_VPN, "").trim().lowercase()
        return value == "true" || value == "1" || value == "yes"
    }
}
