package pt.aguiarvieira.filum.data.media

import io.ktor.client.HttpClient
import io.ktor.client.request.forms.ChannelProvider
import io.ktor.client.request.forms.formData
import io.ktor.client.request.forms.submitFormWithBinaryData
import io.ktor.http.Headers
import io.ktor.http.HttpHeaders
import io.ktor.http.isSuccess
import io.ktor.utils.io.jvm.javaio.toByteReadChannel
import java.io.InputStream
import pt.aguiarvieira.filum.data.reddit.RedditApiException
import pt.aguiarvieira.filum.data.reddit.dto.MediaLeaseDto

/** A file to upload, opened only when it is sent, so large videos stream instead of sitting in memory. */
class UploadFile(val fileName: String, val mimeType: String, val size: Long, val open: () -> InputStream) {
    companion object {
        fun of(bytes: ByteArray, fileName: String, mimeType: String) =
            UploadFile(fileName, mimeType, bytes.size.toLong()) { bytes.inputStream() }
    }
}

/**
 * Step 2 of an image or video post: uploads the file to the bucket Reddit leased (a plain multipart
 * POST with the lease's fields, no Reddit credentials) and returns the file's URL for `api/submit`.
 */
class MediaUploader(private val http: HttpClient) {

    suspend fun upload(lease: MediaLeaseDto, file: UploadFile): String {
        val action = lease.args.action.let { if (it.startsWith("//")) "https:$it" else it }
        val response = http.submitFormWithBinaryData(
            url = action,
            formData = formData {
                lease.args.fields.forEach { append(it.name, it.value) }
                append(
                    "file",
                    ChannelProvider(file.size) { file.open().toByteReadChannel() },
                    Headers.build {
                        append(HttpHeaders.ContentType, file.mimeType)
                        append(HttpHeaders.ContentDisposition, "filename=\"${file.fileName}\"")
                    },
                )
            },
        )
        if (!response.status.isSuccess()) throw RedditApiException(response.status.value, "Upload failed (HTTP ${response.status.value})")
        val key = lease.args.fields.firstOrNull { it.name == "key" }?.value
            ?: throw RedditApiException(500, "Reddit's upload lease had no file key")
        return "$action/$key"
    }
}
