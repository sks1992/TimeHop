package sk.sksv.timepassapp.feature.safety.domain.usecase

import sk.sksv.timepassapp.core.model.DeepLinkTarget
import java.net.URI
import javax.inject.Inject

/**
 * Pure Kotlin parser mapping TimeHop custom links (`timehop://post/{id}`, `timehop://user/{id}`)
 * and HTTPS App Links (`https://timehop.app/post/{id}`, `/user/{id}`, `/@{username}`) into routes.
 */
class ParseDeepLinkUseCase @Inject constructor() {

    operator fun invoke(rawUrl: String?): DeepLinkTarget? {
        val trimmed = rawUrl?.trim()?.takeIf { it.isNotEmpty() } ?: return null
        val uri = try {
            URI(trimmed)
        } catch (_: Throwable) {
            return null
        }

        val scheme = uri.scheme?.lowercase().orEmpty()
        val host = uri.host?.lowercase().orEmpty()
        val pathSegments = uri.path
            .orEmpty()
            .split('/')
            .map { it.trim() }
            .filter { it.isNotEmpty() }

        return when (scheme) {
            "timehop" -> parseCustomScheme(host, pathSegments)
            "https", "http" -> parseWebLink(host, pathSegments)
            else -> null
        }
    }

    private fun parseCustomScheme(host: String, segments: List<String>): DeepLinkTarget? {
        val firstSegment = segments.firstOrNull()?.takeIf { it.isNotBlank() } ?: return null
        return when (host) {
            "post", "posts" -> DeepLinkTarget.PostDetail(firstSegment)
            "user", "profile" -> DeepLinkTarget.UserProfile(firstSegment)
            "u", "mention" -> DeepLinkTarget.UserMention(firstSegment.removePrefix("@"))
            else -> null
        }
    }

    private fun parseWebLink(host: String, segments: List<String>): DeepLinkTarget? {
        if (host != "timehop.app" && host != "www.timehop.app") return null
        if (segments.isEmpty()) return null
        val head = segments.first()
        if (head.startsWith("@") && head.length > 1) {
            return DeepLinkTarget.UserMention(head.removePrefix("@"))
        }
        val second = segments.getOrNull(1)?.takeIf { it.isNotBlank() } ?: return null
        return when (head.lowercase()) {
            "post", "posts" -> DeepLinkTarget.PostDetail(second)
            "user", "profile" -> DeepLinkTarget.UserProfile(second)
            "u" -> DeepLinkTarget.UserMention(second.removePrefix("@"))
            else -> null
        }
    }
}
