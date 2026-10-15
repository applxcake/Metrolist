package com.metrolist.shared.ui.screens

import com.metrolist.shared.utils.getUrlHost
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith
import kotlin.test.assertNull
import kotlin.test.assertTrue

class AboutContentTest {
    @Test
    fun contributorProfilesKeepCustomAvatarsAndOptionalLinks() {
        val contributor =
            AboutContributor(
                name = "Contributor",
                role = AboutContributorRole.DESKTOP_DEVELOPMENT,
                githubHandle = "contributor",
                customAvatarUrl = "https://example.org/avatar.png",
                avatarShape = AboutAvatarShape.GEM,
            )

        assertEquals("https://example.org/avatar.png", contributor.avatarUrl)
        assertEquals("https://github.com/contributor", contributor.githubUrl)
        assertNull(contributor.websiteUrl)
        assertNull(contributor.sponsorUrl)
        assertNull(contributor.copy(githubHandle = null).githubUrl)
        assertFailsWith<IllegalStateException> {
            contributor.copy(githubHandle = null, customAvatarUrl = null)
        }
    }

    @Test
    fun aboutLinksSeparateCommunityActionsFromLicenseWithoutLosingDestinations() {
        assertEquals(
            listOf(AboutCommunityLinkKind.DISCORD, AboutCommunityLinkKind.TELEGRAM, AboutCommunityLinkKind.REPOSITORY),
            aboutCommunityLinks.map { it.kind },
        )
        val links = aboutCommunityLinks + aboutLicenseLink
        assertEquals(AboutCommunityLinkKind.entries.toSet(), links.map { it.kind }.toSet())
        assertEquals(links.size, links.map { it.url }.distinct().size)
        links.forEach { link ->
            assertTrue(link.url.startsWith("https://"))
            assertTrue(!getUrlHost(link.url).isNullOrBlank())
        }
    }

    @Test
    fun contributorCatalogRetainsProfilesAndResolvableSheetLinks() {
        assertEquals(
            AboutContributors.all.size,
            AboutContributors.all
                .map { it.name }
                .distinct()
                .size,
        )
        AboutContributors.all.forEach { contributor ->
            assertTrue(contributor.avatarUrl.startsWith("https://"))
            assertTrue(!getUrlHost(contributor.avatarUrl).isNullOrBlank())
            listOfNotNull(contributor.githubUrl, contributor.websiteUrl, contributor.sponsorUrl).forEach { url ->
                assertTrue(url.startsWith("https://"))
                assertTrue(!getUrlHost(url).isNullOrBlank())
            }
        }
    }
}
