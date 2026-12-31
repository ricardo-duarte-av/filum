package pt.aguiarvieira.filum.data.media

import io.ktor.client.HttpClient
import io.ktor.client.request.forms.formData
import io.ktor.client.request.forms.submitFormWithBinaryData
import io.ktor.http.Headers
import io.ktor.http.HttpHeaders
import io.ktor.http.isSuccess
import pt.aguiarvieira.filum.data.reddit.RedditApiException
import pt.aguiarvieira.filum.data.reddit.dto.MediaLeaseDto

/**
 * Step 2 of an image post: uploads the file to the bucket Reddit leased (a plain multipart POST with
 * the lease's fields, no Reddit credentials) and returns the file's URL for `api/submit`.
 */
class MediaUploader(private val http: HttpClient) {

    suspend fun upload(lease: MediaLeaseDto, bytes: ByteArray, fileName: String, mimeType: String): String {
        val action = lease.args.action.let { if (it.startsWith("//")) "https:$it" else it }
        val response = http.submitFormWithBinaryData(
            url = action,
            formData = formData {
                lease.args.fields.forEach { append(it.name, it.value) }
                append(
                    "file",
                    bytes,
                    Headers.build {
                        append(HttpHeaders.ContentType, mimeType)
                        append(HttpHeaders.ContentDisposition, "filename=\"$fileName\"")
                    },
                )
            },
        )
        if (!response.status.isSuccess()) throw RedditApiException(response.status.value, "Image upload failed (HTTP ${response.status.value})")
        val key = lease.args.fields.firstOrNull { it.name == "key" }?.value
            ?: throw RedditApiException(500, "Reddit's upload lease had no file key")
        return "$action/$key"
    }
}
