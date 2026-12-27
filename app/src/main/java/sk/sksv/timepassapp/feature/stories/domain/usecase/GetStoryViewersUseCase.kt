package sk.sksv.timepassapp.feature.stories.domain.usecase

import sk.sksv.timepassapp.core.common.AppResult
import sk.sksv.timepassapp.core.model.StoryViewer
import sk.sksv.timepassapp.feature.stories.domain.repository.StoryRepository
import javax.inject.Inject

/** Loads viewers who opened the owner's story ("Seen by" sheet). */
class GetStoryViewersUseCase @Inject constructor(
    private val storyRepository: StoryRepository,
) {
    suspend operator fun invoke(storyId: String, requesterId: String): AppResult<List<StoryViewer>> {
        val normalizedStoryId = storyId.trim()
        val normalizedRequesterId = requesterId.trim()
        if (normalizedStoryId.isEmpty() || normalizedRequesterId.isEmpty()) {
            return AppResult.Error("Story and user IDs are required")
        }
        return storyRepository.getStoryViewers(normalizedStoryId, normalizedRequesterId)
    }
}
