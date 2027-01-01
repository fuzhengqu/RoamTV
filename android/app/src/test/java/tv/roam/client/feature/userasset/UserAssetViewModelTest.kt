package tv.roam.client.feature.userasset
import android.app.Application
import tv.roam.client.AppConfig
import tv.roam.client.dto.GitHubRelease
import tv.roam.client.dto.entities.AssetUrlCache
import tv.roam.client.dto.entities.AssetUrlItem
import tv.roam.client.extension.concatUrl
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertFalse
import org.junit.jupiter.api.Assertions.assertNull
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.Test
import org.mockito.Mockito.mock

class UserAssetViewModelTest {
    private val viewModel = UserAssetViewModel(mock(Application::class.java))

    @Test
    fun builtInIdentitySurvivesReloadAndSourceChange() {
        val first = viewModel.buildAssetList(null, "first/source")
        val reloaded = viewModel.buildAssetList(emptyList(), "second/source")

        assertEquals(3, first.size)
        assertEquals(first.size, first.map { it.guid }.distinct().size)
        assertEquals(first.map { it.guid }, reloaded.map { it.guid })
        assertTrue(reloaded.all { it.assetUrl.locked == true })
        assertEquals(
            AppConfig.GEOIP_ONLY_CN_PRIVATE_URL,
            reloaded.single { it.assetUrl.remarks == AppConfig.GEOIP_ONLY_CN_PRIVATE_DAT }.assetUrl.url,
        )
    }

    @Test
    fun savedAssetKeepsItsIdentityAndReplacesMatchingBuiltIn() {
        val saved = AssetUrlCache("saved-guid", AssetUrlItem(AppConfig.GEOSITE_DAT, "https://example.invalid/geosite.dat"))
        val custom = AssetUrlCache("custom-guid", AssetUrlItem("custom.dat", "file"))
        val builtIns = viewModel.buildAssetList(emptyList(), "source")
        val rows = viewModel.buildAssetList(listOf(saved, custom), "source")

        assertEquals(4, rows.size)
        assertEquals(saved, rows.single { it.assetUrl.remarks == saved.assetUrl.remarks })
        assertEquals(custom, rows.single { it.guid == custom.guid })
        assertEquals(
            builtIns.filter { it.assetUrl.remarks != AppConfig.GEOSITE_DAT }.map { it.guid },
            rows.filter { it.assetUrl.locked == true }.map { it.guid },
        )
    }

    @Test
    fun previousReleaseFallbackOnlyAppliesToLockedLatestBuiltinAsset() {
        val latest = String.format(AppConfig.GITHUB_DOWNLOAD_URL, "source")
        val builtIn = AssetUrlItem(
            AppConfig.GEOSITE_DAT,
            latest.concatUrl(AppConfig.GEOSITE_DAT),
            locked = true,
        )

        assertTrue(UserAssetViewModel.shouldRetryFromPreviousRelease(builtIn, latest))
        assertFalse(UserAssetViewModel.shouldRetryFromPreviousRelease(
            builtIn.copy(url = "https://example.invalid/geosite.dat"),
            latest,
        ))
        assertFalse(UserAssetViewModel.shouldRetryFromPreviousRelease(
            builtIn.copy(locked = false),
            latest,
        ))
    }

    @Test
    fun previousReleaseAssetUrlUsesThePreviousNonPrereleaseRelease() {
        val releases = arrayOf(
            GitHubRelease("latest", "", emptyList()),
            GitHubRelease(
                "pre",
                "",
                listOf(GitHubRelease.Asset(AppConfig.GEOSITE_DAT, "pre-url")),
                prerelease = true,
            ),
            GitHubRelease(
                "previous",
                "",
                listOf(GitHubRelease.Asset(AppConfig.GEOSITE_DAT, "previous-url")),
            ),
        )

        assertEquals(
            "previous-url",
            UserAssetViewModel.previousReleaseAssetUrl(releases, AppConfig.GEOSITE_DAT),
        )
        assertNull(UserAssetViewModel.previousReleaseAssetUrl(releases, "other.dat"))
        assertNull(UserAssetViewModel.previousReleaseAssetUrl(null, AppConfig.GEOSITE_DAT))
    }
}
