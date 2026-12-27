package sk.sksv.timepassapp.feature.search.domain

import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import sk.sksv.timepassapp.core.common.AppResult
import sk.sksv.timepassapp.core.firebase.dto.PostDto
import sk.sksv.timepassapp.core.model.MediaType
import sk.sksv.timepassapp.core.model.Post
import sk.sksv.timepassapp.feature.create.FakePostRepository
import sk.sksv.timepassapp.feature.create.domain.model.UploadedMedia
import sk.sksv.timepassapp.feature.create.domain.usecase.CreatePostUseCase
import sk.sksv.timepassapp.feature.create.domain.usecase.ExtractHashtagsUseCase
import sk.sksv.timepassapp.feature.search.FakeSearchRepository
import sk.sksv.timepassapp.feature.search.domain.usecase.GetExplorePostsUseCase
import sk.sksv.timepassapp.feature.search.domain.usecase.SearchPostsByHashtagUseCase

class HashtagAndExploreUseCasesTest {

    @Test
    fun extractHashtags_normalizesLowercaseDeduplicatesAndPreservesOrder() {
        val extract = ExtractHashtagsUseCase()
        val tags = extract("Golden #Sunset at #Goa! #sunset #travel_2026 #")
        assertEquals(listOf("sunset", "goa", "travel_2026"), tags)
    }

    @Test
    fun postDto_mapsCarouselUrlsAndHashtagsToDomain() {
        val post = PostDto(
            id = "p1",
            authorId = "u1",
            caption = "Weekend #Beach #Sun",
            photoUrl = "https://img/1.jpg",
            photoUrls = listOf("https://img/1.jpg", "https://img/2.jpg", "https://img/3.jpg"),
            hashtags = listOf("beach", "sun"),
        ).toDomain()

        assertTrue(post.isCarousel)
        assertEquals(listOf("https://img/1.jpg", "https://img/2.jpg", "https://img/3.jpg"), post.mediaUrls)
        assertEquals(listOf("beach", "sun"), post.hashtags)
    }

    @Test
    fun createCarouselPost_validatesCountAndCreatesMultiPhotoPost() = runTest {
        val repo = FakePostRepository()
        val createPost = CreatePostUseCase(repo)

        val empty = createPost("u1", emptyList<UploadedMedia>(), "No photos")
        assertTrue(empty is AppResult.Error)

        val tooMany = createPost(
            "u1",
            (1..6).map { UploadedMedia(MediaType.IMAGE, "https://img/$it.jpg") },
            "Too many",
        )
        assertTrue(tooMany is AppResult.Error)

        val withVideo = createPost(
            "u1",
            listOf(
                UploadedMedia(MediaType.IMAGE, "https://img/1.jpg"),
                UploadedMedia(MediaType.VIDEO, "https://vid/2.mp4"),
            ),
            "Mixed",
        )
        assertTrue(withVideo is AppResult.Error)

        val valid = createPost(
            "u1",
            listOf(
                UploadedMedia(MediaType.IMAGE, "https://img/1.jpg"),
                UploadedMedia(MediaType.IMAGE, "https://img/2.jpg"),
            ),
            "Carousel #Weekend",
        ) as AppResult.Success
        assertTrue(valid.data.isCarousel)
        assertEquals(listOf("https://img/1.jpg", "https://img/2.jpg"), valid.data.mediaUrls)
        assertEquals(listOf("weekend"), valid.data.hashtags)
    }

    @Test
    fun searchPostsByHashtag_andGetExplorePosts_returnMatchingPostsNewestFirst() = runTest {
        val posts = listOf(
            Post(id = "p1", authorId = "u1", caption = "#sunset", photoUrl = "img1", hashtags = listOf("sunset"), createdAtMillis = 100L),
            Post(id = "p2", authorId = "u2", caption = "#coffee", photoUrl = "img2", hashtags = listOf("coffee"), createdAtMillis = 200L),
            Post(id = "p3", authorId = "u3", caption = "#Sunset #beach", photoUrl = "img3", hashtags = listOf("sunset", "beach"), createdAtMillis = 300L),
        )
        val repo = FakeSearchRepository(posts = posts)
        val searchHashtag = SearchPostsByHashtagUseCase(repo)
        val getExplore = GetExplorePostsUseCase(repo)

        val blankResult = searchHashtag("#  ") as AppResult.Success
        assertTrue(blankResult.data.isEmpty())

        val tagMatches = searchHashtag("#Sunset") as AppResult.Success
        assertEquals(listOf("p3", "p1"), tagMatches.data.map { it.id })

        val explore = getExplore(limit = 2) as AppResult.Success
        assertEquals(listOf("p3", "p2"), explore.data.map { it.id })
    }
}
