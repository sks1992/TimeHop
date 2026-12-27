package sk.sksv.timepassapp.feature.stories.domain.usecase

import sk.sksv.timepassapp.core.common.AppResult
import sk.sksv.timepassapp.feature.stories.domain.repository.StoryRepository
import javax.inject.Inject

/** Validates ownership inputs and deletes the user's own story. */
class DeleteStoryUseCase @Inject constructor(
    private val storyRepository: StoryRepository,
) {
    suspend operator fun invoke(storyId: String, requesterId: String): AppResult<Unit> {
        val normalizedStoryId = storyId.trim()
        val normalizedRequesterId = requesterId.trim()
        if (normalizedRequesterId.isEmpty()) {
            return AppResult.Error("Sign in required to delete a story")
        }
        if (normalizedStoryId.isEmpty()) {
            return AppResult.Error("Story ID is required")
        }
        return storyRepository.deleteStory(normalizedStoryId, normalizedRequesterId)
    }
}
