package sk.sksv.timepassapp.feature.stories.domain.usecase

import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.map
import sk.sksv.timepassapp.core.common.AppResult
import sk.sksv.timepassapp.core.model.Story
import sk.sksv.timepassapp.core.model.StoryGroup
import sk.sksv.timepassapp.feature.stories.domain.repository.StoryRepository
import javax.inject.Inject

/**
 * Streams active (non-expired) stories grouped by author, prioritizing own story first,
 * followed by creators with unviewed stories, then viewed creators.
 */
class GetActiveStoriesUseCase @Inject constructor(
    private val storyRepository: StoryRepository,
) {
    operator fun invoke(
        viewerUid: String,
        nowMillis: Long = System.currentTimeMillis(),
    ): Flow<AppResult<List<StoryGroup>>> {
        val normalizedUid = viewerUid.trim()
        if (normalizedUid.isEmpty()) {
            return flowOf(AppResult.Success(emptyList()))
        }
        return storyRepository.observeActiveStories(normalizedUid, nowMillis).map { result ->
            when (result) {
                is AppResult.Error -> result
                is AppResult.Success -> AppResult.Success(
                    groupAndSortStories(
                        rawGroups = result.data,
                        viewerUid = normalizedUid,
                        nowMillis = nowMillis,
                    ),
                )
            }
        }
    }

    companion object {
        fun groupAndSortStories(
            rawGroups: List<StoryGroup>,
            viewerUid: String,
            nowMillis: Long,
        ): List<StoryGroup> {
            val flattened = rawGroups.flatMap { it.stories }
                .filter { !it.isExpiredAt(nowMillis) }
            if (flattened.isEmpty()) return emptyList()

            return flattened
                .groupBy { it.authorId }
                .map { (authorId, authorStories) ->
                    val sortedStories = authorStories.sortedWith(
                        compareBy<Story> { it.createdAtMillis }.thenBy { it.id },
                    )
                    val first = sortedStories.first()
                    val isOwn = authorId == viewerUid
                    val hasUnviewed = sortedStories.any { !it.isViewedByViewer }
                    StoryGroup(
                        authorId = authorId,
                        authorUsername = first.authorUsername,
                        authorDisplayName = first.authorDisplayName,
                        authorPhotoUrl = first.authorPhotoUrl,
                        stories = sortedStories,
                        isOwnStory = isOwn,
                        hasUnviewed = !isOwn && hasUnviewed,
                    )
                }
                .sortedWith(
                    compareByDescending<StoryGroup> { it.isOwnStory }
                        .thenByDescending { it.hasUnviewed }
                        .thenByDescending { it.stories.lastOrNull()?.createdAtMillis ?: 0L },
                )
        }
    }
}
