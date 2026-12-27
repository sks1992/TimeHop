package sk.sksv.timepassapp.feature.create.domain.repository

import kotlinx.coroutines.flow.Flow
import sk.sksv.timepassapp.core.common.AppResult
import sk.sksv.timepassapp.core.model.Post
import sk.sksv.timepassapp.feature.create.domain.model.UploadedMedia

/** Contract for creating, reading, and deleting photo and short video posts. */
interface PostRepository {
    suspend fun createPost(
        authorId: String,
        localPhotoUri: String,
        caption: String,
    ): AppResult<Post>

    suspend fun createMediaPost(
        authorId: String,
        uploadedMedia: UploadedMedia,
        caption: String,
    ): AppResult<Post>

    suspend fun createCarouselPost(
        authorId: String,
        uploadedMedia: List<UploadedMedia>,
        caption: String,
    ): AppResult<Post>

    fun observeUserPosts(authorId: String): Flow<AppResult<List<Post>>>

    fun observePostById(postId: String): Flow<AppResult<Post>>

    suspend fun updatePostCaption(
        postId: String,
        requesterId: String,
        caption: String,
    ): AppResult<Unit>

    suspend fun deletePost(postId: String, requesterId: String): AppResult<Unit>
}
