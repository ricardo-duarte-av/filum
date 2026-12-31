package pt.aguiarvieira.filum.data.reddit

import kotlinx.serialization.json.Json

/** Reddit's JSON is loose: many fields are optional, sometimes null, sometimes `""` or `false`. */
val RedditJson: Json = Json {
    ignoreUnknownKeys = true
    explicitNulls = false
    coerceInputValues = true
    isLenient = true
}
