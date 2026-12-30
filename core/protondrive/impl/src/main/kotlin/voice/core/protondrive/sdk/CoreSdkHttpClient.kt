package voice.core.protondrive.sdk

import java.io.IOException
import java.io.InputStream
import java.util.concurrent.atomic.AtomicBoolean
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import me.proton.core.domain.entity.UserId
import me.proton.core.network.data.ApiProvider
import me.proton.core.network.data.ProtonErrorException
import me.proton.core.network.domain.ApiResult
import me.proton.drive.sdk.SdkHttpClient
import me.proton.drive.sdk.SdkHttpClientException
import me.proton.drive.sdk.SdkHttpRequest
import me.proton.drive.sdk.SdkHttpRequestType
import me.proton.drive.sdk.SdkHttpResponse
import okhttp3.MediaType
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.RequestBody
import okhttp3.RequestBody.Companion.toRequestBody
import okhttp3.ResponseBody
import okio.BufferedSink
import okio.source
import retrofit2.Response

/**
 * Sends every Drive SDK request through ProtonCore's [ApiProvider], so the session (Bearer token,
 * refresh, human verification, failover) is handled by the same network stack the login uses. The
 * SDK retries 429 and 5xx itself, so connection-error retries are disabled here.
 */
internal class CoreSdkHttpClient(
  private val userId: UserId,
  private val apiProvider: ApiProvider,
) : SdkHttpClient {

  override suspend fun execute(request: SdkHttpRequest): SdkHttpResponse {
    val body = request.toRequestBody()
    val result =
      apiProvider.get<HttpSdkApi>(userId).invoke(forceNoRetryOnConnectionErrors = true) {
        send(request, body)
      }
    return result.toSdkResponse()
  }

  private suspend fun HttpSdkApi.send(
    request: SdkHttpRequest,
    body: RequestBody?,
  ): Response<ResponseBody> =
    with(request) {
      when (method.uppercase()) {
        "GET" -> get(url, headers)
        "POST" -> post(url, headers, body ?: EMPTY_BODY)
        "PUT" -> put(url, headers, body ?: EMPTY_BODY)
        "DELETE" -> delete(url, headers, body ?: EMPTY_BODY)
        else ->
          throw SdkHttpClientException.Connection(
            IllegalArgumentException("Unsupported method: $method"),
          )
      }
    }

  private fun ApiResult<Response<ResponseBody>>.toSdkResponse(): SdkHttpResponse =
    when (this) {
      is ApiResult.Success ->
        SdkHttpResponse(
          statusCode = value.code(),
          headers = value.headers().toMultimapKeepingCase(),
          body = value.body()?.byteStream() ?: value.errorBody()?.byteStream(),
        )

      is ApiResult.Error.Http ->
        (cause as? ProtonErrorException)?.let { error ->
          SdkHttpResponse(
            statusCode = error.response.code,
            headers = error.response.headers.toMultimapKeepingCase(),
            body = error.response.body.byteStream(),
          )
        } ?: throw toSdkHttpClientException()

      is ApiResult.Error.Timeout,
      is ApiResult.Error.Connection,
      is ApiResult.Error.Parse -> throw toSdkHttpClientException()
    }

  private fun okhttp3.Headers.toMultimapKeepingCase(): Map<String, List<String>> =
    names().associateWith { values(it) }

  companion object {
    private val EMPTY_BODY = ByteArray(0).toRequestBody()

    // Only a block upload is streamed; every other body is buffered so that Core's interceptors
    // may read it, and a resend (token refresh) works.
    private suspend fun SdkHttpRequest.toRequestBody(): RequestBody? {
      val stream: InputStream? = body
      return when {
        stream != null && type == SdkHttpRequestType.STORAGE_UPLOAD ->
          UploadStreamBody(stream, contentLength)

        stream != null ->
          withContext(Dispatchers.IO) { stream.readBytes() }.toRequestBody(contentTypeFrom(headers))

        method.equals("GET", ignoreCase = true) -> null
        else -> EMPTY_BODY
      }
    }

    private fun contentTypeFrom(headers: Map<String, String>): MediaType? =
      headers.entries
        .firstOrNull { it.key.equals("Content-Type", ignoreCase = true) }
        ?.value
        ?.toMediaType()

    private fun ApiResult.Error.toSdkHttpClientException(): SdkHttpClientException =
      when (this) {
        is ApiResult.Error.Timeout -> SdkHttpClientException.Timeout(cause)
        is ApiResult.Error.Connection -> SdkHttpClientException.Connection(cause)
        is ApiResult.Error.Parse -> SdkHttpClientException.Parse(cause)
        is ApiResult.Error.Http ->
          SdkHttpClientException.Http(
              statusCode = httpCode,
              protonCode = proton?.code,
              retryAfter = retryAfter,
              message = cause?.message,
            )
            .also { exception -> cause?.let(exception::addSuppressed) }
      }
  }
}

// Streams the body once; a negative length makes OkHttp send it chunked.
private class UploadStreamBody(
  private val stream: InputStream,
  private val length: Long,
) : RequestBody() {

  private val sent = AtomicBoolean(false)

  override fun contentType(): MediaType? = null

  override fun contentLength(): Long = length

  override fun isOneShot(): Boolean = true

  override fun writeTo(sink: BufferedSink) {
    if (sent.getAndSet(true)) throw IOException("The upload stream was already sent")
    sink.writeAll(stream.source())
  }
}
