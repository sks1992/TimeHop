package sk.sksv.timepassapp.feature.stories

import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.map
import sk.sksv.timepassapp.core.common.AppResult
import sk.sksv.timepassapp.core.model.Story
import sk.sksv.timepassapp.core.model.StoryGroup
import sk.sksv.timepassapp.core.model.StoryViewer
import sk.sksv.timepassapp.core.model.User
import sk.sksv.timepassapp.feature.create.domain.model.UploadedMedia
import sk.sksv.timepassapp.feature.stories.domain.repository.StoryRepository

class FakeStoryRepository(
    initialUsers: Map<String, User> = emptyMap(),
) : StoryRepository {

    private val users = initialUsers.toMutableMap()
    private val followedByUser = mutableMapOf<String, Set<String>>()
    private val storiesFlow = MutableStateFlow<List<Story>>(emptyList())
    private val viewsByStory = mutableMapOf<String, MutableList<StoryViewer>>()
    private var nextId = 1

    var observeError: String? = null
    var publishError: String? = null
    var markViewedError: String? = null
    var viewersError: String? = null
    var deleteError: String? = null

    val markedViewCalls = mutableListOf<Pair<String, String>>()

    fun seedFollowing(uid: String, followedIds: Set<String>) {
        followedByUser[uid] = followedIds
    }

    fun seedUsers(vararg seeded: User) {
        seeded.forEach { users[it.uid] = it }
    }

    fun seedStories(stories: List<Story>) {
        storiesFlow.value = stories
    }

    fun seedViewers(storyId: String, viewers: List<StoryViewer>) {
        viewsByStory[storyId] = viewers.toMutableList()
    }

    override fun observeActiveStories(viewerUid: String, nowMillis: Long): Flow<AppResult<List<StoryGroup>>> {
        return storiesFlow.map { allStories ->
            observeError?.let { return@map AppResult.Error(it) }
            val allowed = (followedByUser[viewerUid].orEmpty()) + viewerUid
            val groups = allStories
                .filter { it.authorId in allowed && !it.isExpiredAt(nowMillis) }
                .map { story ->
                    val author = users[story.authorId]
                    val viewed = story.authorId == viewerUid ||
                        viewsByStory[story.id].orEmpty().any { it.uid == viewerUid }
                    story.copy(
                        isViewedByViewer = viewed,
                        authorUsername = author?.username ?: story.authorUsername,
                        authorDisplayName = author?.displayName ?: story.authorDisplayName,
                        authorPhotoUrl = author?.photoUrl ?: story.authorPhotoUrl,
                    )
                }
                .groupBy { it.authorId }
                .map { (authorId, authorStories) ->
                    val first = authorStories.first()
                    val isOwn = authorId == viewerUid
                    StoryGroup(
                        authorId = authorId,
                        authorUsername = first.authorUsername,
                        authorDisplayName = first.authorDisplayName,
                        authorPhotoUrl = first.authorPhotoUrl,
                        stories = authorStories,
                        isOwnStory = isOwn,
                        hasUnviewed = !isOwn && authorStories.any { !it.isViewedByViewer },
                    )
                }
            AppResult.Success(groups)
        }
    }

    override suspend fun publishStory(
        authorId: String,
        uploadedMedia: UploadedMedia,
        nowMillis: Long,
        expiresAtMillis: Long,
    ): AppResult<Story> {
        publishError?.let { return AppResult.Error(it) }
        val author = users[authorId]
        val story = Story(
            id = "story-${nextId++}",
            authorId = authorId,
            mediaType = uploadedMedia.mediaType,
            mediaUrl = uploadedMedia.secureUrl,
            thumbnailUrl = uploadedMedia.thumbnailUrl,
            durationMs = uploadedMedia.durationMs,
            createdAtMillis = nowMillis,
            expiresAtMillis = expiresAtMillis,
            isViewedByViewer = true,
            authorUsername = author?.username.orEmpty(),
            authorDisplayName = author?.displayName.orEmpty(),
            authorPhotoUrl = author?.photoUrl.orEmpty(),
        )
        storiesFlow.value = storiesFlow.value + story
        return AppResult.Success(story)
    }

    override suspend fun markStoryViewed(storyId: String, viewerUid: String): AppResult<Unit> {
        markViewedError?.let { return AppResult.Error(it) }
        markedViewCalls += storyId to viewerUid
        val viewer = users[viewerUid]
        val existing = viewsByStory.getOrPut(storyId) { mutableListOf() }
        if (existing.none { it.uid == viewerUid }) {
            existing += StoryViewer(
                uid = viewerUid,
                username = viewer?.username.orEmpty(),
                displayName = viewer?.displayName.orEmpty(),
                photoUrl = viewer?.photoUrl.orEmpty(),
                viewedAtMillis = 1_000L,
            )
        }
        return AppResult.Success(Unit)
    }

    override suspend fun getStoryViewers(storyId: String, requesterId: String): AppResult<List<StoryViewer>> {
        viewersError?.let { return AppResult.Error(it) }
        val story = storiesFlow.value.firstOrNull { it.id == storyId }
            ?: return AppResult.Error("Story not found")
        if (story.authorId != requesterId) {
            return AppResult.Error("You can only view insights for your own story")
        }
        return AppResult.Success(viewsByStory[storyId].orEmpty())
    }

    override suspend fun deleteStory(storyId: String, requesterId: String): AppResult<Unit> {
        deleteError?.let { return AppResult.Error(it) }
        val story = storiesFlow.value.firstOrNull { it.id == storyId }
            ?: return AppResult.Error("Story not found")
        if (story.authorId != requesterId) {
            return AppResult.Error("You can only delete your own story")
        }
        storiesFlow.value = storiesFlow.value.filterNot { it.id == storyId }
        viewsByStory.remove(storyId)
        return AppResult.Success(Unit)
    }
}
