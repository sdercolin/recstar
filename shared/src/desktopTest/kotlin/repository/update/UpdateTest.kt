package repository.update

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull
import kotlin.test.assertTrue

class UpdateTest {
    private fun release(
        tag: String,
        prerelease: Boolean = false,
        draft: Boolean = false,
        platforms: List<String> = listOf("win64.zip"),
    ) = Release(
        htmlUrl = "https://github.com/sdercolin/recstar/releases/tag/$tag",
        tagName = tag,
        publishedAt = "2027-01-01T12:00:00Z",
        prerelease = prerelease,
        draft = draft,
        assets = platforms.map { Asset("https://example.com/recstar-$tag-$it", "recstar-$tag-$it") } +
            Asset("https://example.com/recstar-$tag.apk", "recstar-$tag.apk"),
    )

    @Test
    fun versionComparison() {
        assertTrue(Version.from("1.10.0")!! > Version.from("1.9.9")!!)
        assertEquals(0, Version.from("1.3")!!.compareTo(Version.from("1.3.0")!!))
        assertNull(Version.from("1.3.0-beta"))
    }

    @Test
    fun picksLatestStableReleaseWithMatchingAsset() {
        val releases = listOf(
            release("1.2.1"),
            release("1.3.0"),
            release("1.4.0", prerelease = true),
            release("1.5.0", draft = true),
            release("not-a-version"),
        )
        val update = Update.from(releases, Version.from("1.2.1")!!, "-win64.zip", includePrerelease = false)!!
        assertEquals("1.3.0", update.version.toString())
        assertEquals("recstar-1.3.0-win64.zip", update.fileName)
        assertEquals(listOf("1.3.0"), update.diff.map { it.version.toString() })
    }

    @Test
    fun ignoresReleasesWithoutAssetForPlatform() {
        val releases = listOf(
            release("1.2.0", platforms = listOf("win64.zip", "mac-arm64.dmg")),
            release("1.2.1"),
            release("1.2.2", platforms = listOf("win64.zip", "mac-arm64.dmg")),
            release("1.3.0"),
        )
        val update = Update.from(releases, Version.from("1.2.0")!!, "-mac-arm64.dmg", includePrerelease = false)!!
        assertEquals("1.2.2", update.version.toString())
        assertEquals(listOf("1.2.2"), update.diff.map { it.version.toString() })
    }

    @Test
    fun noUpdateWhenCurrentOrAssetMissing() {
        val releases = listOf(release("1.2.1"), release("1.3.0"))
        assertNull(Update.from(releases, Version.from("1.3.0")!!, "-win64.zip"))
        assertNull(Update.from(releases, Version.from("1.2.1")!!, "-mac-arm64.dmg"))
    }
}
