package pt.aguiarvieira.filum.data.reddit.dto

import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonElement
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive

/**
 * `api_type=json` responses: `{"json": {"errors": [["CODE", "message", "field"]], "data": {...}}}`.
 * Reddit answers 200 even when the action was refused, so [errors] must be checked.
 */
@Serializable
data class JsonApiResponse(val json: JsonApiBody = JsonApiBody())

@Serializable
data class JsonApiBody(
    val errors: List<JsonElement> = emptyList(),
    val data: JsonObject? = null,
) {
    /** The first error's human-readable message, if any. */
    val firstError: String?
        get() = errors.firstOrNull()?.let { error ->
            val parts = (error as? JsonArray)?.mapNotNull { (it as? JsonPrimitive)?.content }.orEmpty()
            parts.getOrNull(1)?.takeIf { it.isNotBlank() } ?: parts.firstOrNull() ?: "Reddit refused the request"
        }
}

/** `data` of `/api/comment` and `/api/editusertext`. */
@Serializable
data class ThingsData(val things: List<Thing> = emptyList())

/** `data` of `/api/submit`. */
@Serializable
data class SubmitData(
    val id: String? = null,
    val name: String? = null,
    val url: String? = null,
)

/** `/r/{sr}/api/link_flair_v2` entry. */
@Serializable
data class FlairDto(
    val id: String,
    val text: String = "",
    @SerialName("text_editable") val textEditable: Boolean = false,
    @SerialName("background_color") val backgroundColor: String? = null,
    @SerialName("text_color") val textColor: String? = null,
    @SerialName("mod_only") val modOnly: Boolean = false,
)

/** `/r/{sr}/about/rules`. */
@Serializable
data class RulesResponse(
    val rules: List<RuleDto> = emptyList(),
    @SerialName("site_rules") val siteRules: List<String> = emptyList(),
)

@Serializable
data class RuleDto(
    @SerialName("short_name") val shortName: String = "",
    @SerialName("violation_reason") val violationReason: String? = null,
    val description: String = "",
    /** "link", "comment" or "all". */
    val kind: String = "all",
)
