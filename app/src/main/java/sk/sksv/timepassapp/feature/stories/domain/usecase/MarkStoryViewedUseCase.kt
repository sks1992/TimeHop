package sk.sksv.timepassapp.feature.stories.domain.usecase

import sk.sksv.timepassapp.core.common.AppResult
import sk.sksv.timepassapp.feature.stories.domain.repository.StoryRepository
import javax.inject.Inject

/** Marks another user's story as viewed by the current viewer (skips own stories). */
class MarkStoryViewedUseCase @Inject constructor(
    private val storyRepository: StoryRepository,
) {
    suspend operator fun invoke(
        storyId: String,
        storyAuthorId: String,
        viewerUid: String,
    ): AppResult<Unit> {
        val normalizedStoryId = storyId.trim()
        val normalizedAuthorId = storyAuthorId.trim()
        val normalizedViewerUid = viewerUid.trim()
        if (normalizedStoryId.isEmpty() || normalizedViewerUid.isEmpty()) {
            return AppResult.Success(Unit)
        }
        if (normalizedAuthorId == normalizedViewerUid) {
            return AppResult.Success(Unit)
        }
        return storyRepository.markStoryViewed(normalizedStoryId, normalizedViewerUid)
    }
}
