package voice.core.protondrive.sdk

import me.proton.core.network.data.protonApi.BaseRetrofitApi
import okhttp3.RequestBody
import okhttp3.ResponseBody
import retrofit2.Response
import retrofit2.http.Body
import retrofit2.http.DELETE
import retrofit2.http.GET
import retrofit2.http.HeaderMap
import retrofit2.http.POST
import retrofit2.http.PUT
import retrofit2.http.Streaming
import retrofit2.http.Url

internal interface HttpSdkApi : BaseRetrofitApi {

  @Streaming
  @GET
  suspend fun get(
    @Url url: String,
    @HeaderMap headers: Map<String, String>,
  ): Response<ResponseBody>

  @POST
  suspend fun post(
    @Url url: String,
    @HeaderMap headers: Map<String, String>,
    @Body body: RequestBody,
  ): Response<ResponseBody>

  @PUT
  suspend fun put(
    @Url url: String,
    @HeaderMap headers: Map<String, String>,
    @Body body: RequestBody,
  ): Response<ResponseBody>

  @DELETE
  suspend fun delete(
    @Url url: String,
    @HeaderMap headers: Map<String, String>,
    @Body body: RequestBody,
  ): Response<ResponseBody>
}
