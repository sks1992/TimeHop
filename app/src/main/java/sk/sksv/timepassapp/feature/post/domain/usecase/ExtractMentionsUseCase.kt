package sk.sksv.timepassapp.feature.post.domain.usecase

import java.util.Locale
import javax.inject.Inject

/** Extracts deduplicated `@username` mentions and assists `@mention` autocomplete text editing. */
class ExtractMentionsUseCase @Inject constructor() {

    operator fun invoke(text: String): List<String> {
        if (text.isBlank()) return emptyList()
        return MENTION_REGEX.findAll(text)
            .map { it.groupValues[1].lowercase(Locale.ROOT) }
            .distinct()
            .toList()
    }

    /**
     * Returns the lowercase prefix after `@` if the end of [text] is currently typing a mention,
     * including `""` immediately after typing `@`, or `null` otherwise.
     */
    fun activeMentionPrefix(text: String): String? {
        val match = ACTIVE_MENTION_SUFFIX_REGEX.find(text) ?: return null
        return match.groupValues[1].lowercase(Locale.ROOT)
    }

    /** Replaces the trailing `@prefix` token in [text] with `@username `. */
    fun applyMentionSuggestion(text: String, username: String): String {
        val cleanUsername = username.trim().removePrefix("@")
        if (cleanUsername.isEmpty()) return text
        val match = ACTIVE_MENTION_SUFFIX_REGEX.find(text) ?: return text
        val prefixStart = match.range.first + match.value.indexOf('@')
        return text.substring(0, prefixStart) + "@$cleanUsername "
    }

    companion object {
        val MENTION_REGEX = Regex("(?:^|\\s)@([A-Za-z0-9_.]{1,30})")
        private val ACTIVE_MENTION_SUFFIX_REGEX = Regex("(?:^|\\s)@([A-Za-z0-9_.]{0,30})$")
    }
}
