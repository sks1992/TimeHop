package sk.sksv.timepassapp.feature.create.domain.usecase

import sk.sksv.timepassapp.feature.create.domain.validation.PostValidator
import javax.inject.Inject

/** Extracts deduplicated lowercase `#hashtags` from post captions in order of appearance. */
class ExtractHashtagsUseCase @Inject constructor() {
    operator fun invoke(caption: String): List<String> = PostValidator.extractHashtags(caption)
}
