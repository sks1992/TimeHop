package sk.sksv.timepassapp.feature.create

import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.map
import sk.sksv.timepassapp.core.common.AppResult
import sk.sksv.timepassapp.core.model.MediaType
import sk.sksv.timepassapp.core.model.Post
import sk.sksv.timepassapp.feature.create.domain.model.UploadedMedia
import sk.sksv.timepassapp.feature.create.domain.repository.PostRepository
import sk.sksv.timepassapp.feature.create.domain.validation.PostValidator

class FakePostRepository : PostRepository {

    var createError: String? = null
    var userPostsError: String? = null
    var postDetailError: String? = null
    var updateCaptionError: String? = null
    var deleteError: String? = null

    val createdPosts = mutableListOf<Post>()
    var lastArgs: Triple<String, String, String>? = null
    var lastMediaPostArgs: Triple<String, UploadedMedia, String>? = null

    private val postsFlow = MutableStateFlow<List<Post>>(emptyList())

    fun seedPosts(vararg posts: Post) {
        postsFlow.value = posts.toList()
    }

    override suspend fun createPost(
        authorId: String,
        localPhotoUri: String,
        caption: String,
    ): AppResult<Post> {
        lastArgs = Triple(authorId, localPhotoUri, caption)
        createError?.let { return AppResult.Error(it) }
        val post = Post(
            id = "post-${createdPosts.size + 1}",
            authorId = authorId,
            caption = caption,
            photoUrl = "data:image/jpeg;base64,stub",
            hashtags = PostValidator.extractHashtags(caption),
            createdAtMillis = 1_700_000_000_000L,
        )
        createdPosts += post
        postsFlow.value = postsFlow.value + post
        return AppResult.Success(post)
    }

    override suspend fun createMediaPost(
        authorId: String,
        uploadedMedia: UploadedMedia,
        caption: String,
    ): AppResult<Post> {
        lastMediaPostArgs = Triple(authorId, uploadedMedia, caption)
        createError?.let { return AppResult.Error(it) }
        val isVideo = uploadedMedia.mediaType == MediaType.VIDEO
        val post = Post(
            id = "post-${createdPosts.size + 1}",
            authorId = authorId,
            caption = caption,
            photoUrl = uploadedMedia.thumbnailUrl.ifBlank { uploadedMedia.secureUrl },
            photoUrls = if (!isVideo) listOf(uploadedMedia.secureUrl) else emptyList(),
            mediaType = uploadedMedia.mediaType,
            videoUrl = if (isVideo) uploadedMedia.secureUrl else "",
            thumbnailUrl = if (isVideo) uploadedMedia.thumbnailUrl else "",
            durationMs = uploadedMedia.durationMs,
            hashtags = PostValidator.extractHashtags(caption),
            createdAtMillis = 1_700_000_000_000L,
        )
        createdPosts += post
        postsFlow.value = postsFlow.value + post
        return AppResult.Success(post)
    }

    override suspend fun createCarouselPost(
        authorId: String,
        uploadedMedia: List<UploadedMedia>,
        caption: String,
    ): AppResult<Post> {
        createError?.let { return AppResult.Error(it) }
        val urls = uploadedMedia.map { it.secureUrl }
        val post = Post(
            id = "post-${createdPosts.size + 1}",
            authorId = authorId,
            caption = caption,
            photoUrl = urls.first(),
            photoUrls = urls,
            mediaType = MediaType.IMAGE,
            hashtags = PostValidator.extractHashtags(caption),
            createdAtMillis = 1_700_000_000_000L,
        )
        createdPosts += post
        postsFlow.value = postsFlow.value + post
        return AppResult.Success(post)
    }

    override fun observeUserPosts(authorId: String): Flow<AppResult<List<Post>>> =
        postsFlow.map { posts ->
            userPostsError?.let { return@map AppResult.Error(it) }
            val filtered = posts
                .filter { it.authorId == authorId }
                .sortedWith(compareByDescending<Post> { it.createdAtMillis }.thenByDescending { it.id })
            AppResult.Success(filtered)
        }

    override fun observePostById(postId: String): Flow<AppResult<Post>> =
        postsFlow.map { posts ->
            postDetailError?.let { return@map AppResult.Error(it) }
            val found = posts.firstOrNull { it.id == postId }
            if (found != null) {
                AppResult.Success(found)
            } else {
                AppResult.Error("Post not found")
            }
        }

    override suspend fun updatePostCaption(
        postId: String,
        requesterId: String,
        caption: String,
    ): AppResult<Unit> {
        updateCaptionError?.let { return AppResult.Error(it) }
        val target = postsFlow.value.firstOrNull { it.id == postId }
            ?: return AppResult.Error("Post not found")
        if (target.authorId != requesterId) {
            return AppResult.Error("You can only edit your own posts")
        }
        postsFlow.value = postsFlow.value.map { post ->
            if (post.id == postId) {
                post.copy(caption = caption, hashtags = PostValidator.extractHashtags(caption))
            } else {
                post
            }
        }
        return AppResult.Success(Unit)
    }

    override suspend fun deletePost(postId: String, requesterId: String): AppResult<Unit> {
        deleteError?.let { return AppResult.Error(it) }
        val target = postsFlow.value.firstOrNull { it.id == postId }
            ?: return AppResult.Error("Post not found")
        if (target.authorId != requesterId) {
            return AppResult.Error("You can only delete your own posts")
        }
        postsFlow.value = postsFlow.value.filterNot { it.id == postId }
        return AppResult.Success(Unit)
    }
}
