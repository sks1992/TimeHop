package sk.sksv.timepassapp.feature.stories.domain.repository

import kotlinx.coroutines.flow.Flow
import sk.sksv.timepassapp.core.common.AppResult
import sk.sksv.timepassapp.core.model.Story
import sk.sksv.timepassapp.core.model.StoryGroup
import sk.sksv.timepassapp.core.model.StoryViewer
import sk.sksv.timepassapp.feature.create.domain.model.UploadedMedia

/** Contract for creating, observing, viewing, and deleting 24-hour ephemeral stories. */
interface StoryRepository {
    fun observeActiveStories(viewerUid: String, nowMillis: Long): Flow<AppResult<List<StoryGroup>>>

    suspend fun publishStory(
        authorId: String,
        uploadedMedia: UploadedMedia,
        nowMillis: Long,
        expiresAtMillis: Long,
    ): AppResult<Story>

    suspend fun markStoryViewed(storyId: String, viewerUid: String): AppResult<Unit>

    suspend fun getStoryViewers(storyId: String, requesterId: String): AppResult<List<StoryViewer>>

    suspend fun deleteStory(storyId: String, requesterId: String): AppResult<Unit>
}
