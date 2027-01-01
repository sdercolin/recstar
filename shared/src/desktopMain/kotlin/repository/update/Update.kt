package repository.update

import androidx.compose.runtime.Immutable
import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable
import util.isDebug
import util.isLinux
import util.isMacOSWithArm
import util.isWindows
import java.time.Instant
import java.time.ZoneId

/**
 * GitHub response for a release.
 */
@Serializable
class Release(
    @SerialName("html_url") val htmlUrl: String,
    @SerialName("tag_name") val tagName: String,
    @SerialName("published_at") val publishedAt: String,
    val prerelease: Boolean,
    val draft: Boolean,
    val assets: List<Asset>,
)

/**
 * GitHub response for a release asset.
 */
@Serializable
class Asset(
    @SerialName("browser_download_url") val browserDownloadUrl: String,
    val name: String,
)

/**
 * A dot-separated numeric version such as `1.3.0`.
 */
@Immutable
data class Version(val parts: List<Int>) : Comparable<Version> {
    override fun compareTo(other: Version): Int {
        for (i in 0 until maxOf(parts.size, other.parts.size)) {
            val diff = parts.getOrElse(i) { 0 } - other.parts.getOrElse(i) { 0 }
            if (diff != 0) return diff
        }
        return 0
    }

    override fun toString(): String = parts.joinToString(".")

    companion object {
        fun from(text: String): Version? {
            val parts = text.removePrefix("v").split('.').map { it.toIntOrNull() ?: return null }
            return Version(parts)
        }
    }
}

/**
 * The update information of the app.
 *
 * @property version The version of the latest update.
 * @property date The date of the update.
 * @property assetUrl The URL of the asset of the update.
 * @property diff The list of the versions that are newer than the current version.
 */
@Immutable
data class Update(
    val version: Version,
    val date: String,
    val assetUrl: String,
    val diff: List<Summary>,
) {
    /**
     * The summary of an update among [Update.diff].
     *
     * @property version The version of the update.
     * @property pageUrl The URL of the page of the update.
     * @property date The date of the update.
     */
    @Immutable
    data class Summary(
        val version: Version,
        val pageUrl: String,
        val date: String,
    )

    val fileName: String
        get() = assetUrl.substringAfterLast('/')

    companion object {
        fun from(
            releases: List<Release>,
            currentVersion: Version,
            assetSuffix: String,
            includePrerelease: Boolean = isDebug,
        ): Update? {
            val newReleases = releases
                .mapNotNull { release -> Version.from(release.tagName)?.let { it to release } }
                .filter { it.first > currentVersion }
                .filterNot { it.second.draft || (it.second.prerelease && !includePrerelease) }
                .sortedBy { it.first }

            val latestIndex = newReleases.indexOfLast { (_, release) ->
                release.assets.any { it.name.endsWith(assetSuffix) }
            }
            if (latestIndex < 0) return null
            val latest = newReleases[latestIndex]
            val asset = latest.second.assets.first { it.name.endsWith(assetSuffix) }

            val diff = newReleases.take(latestIndex + 1).reversed().map { (version, release) ->
                Summary(version, release.htmlUrl, parseLocalDate(release.publishedAt))
            }
            return Update(
                version = latest.first,
                assetUrl = asset.browserDownloadUrl,
                diff = diff,
                date = parseLocalDate(latest.second.publishedAt),
            )
        }

        val currentAssetSuffix: String?
            get() = when {
                isWindows -> "-win64.zip"
                isMacOSWithArm -> "-mac-arm64.dmg"
                isLinux -> "-amd64.deb"
                else -> null
            }

        private fun parseLocalDate(isoTime: String) =
            Instant.parse(isoTime).atZone(ZoneId.systemDefault()).toLocalDate().toString()
    }
}
