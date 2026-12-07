// 담당: 고영창 (공통) | 서버 연결 — 토큰을 자동으로 붙인다
// 사용법: MemberApi api = ApiClient.create(MemberApi.class);   (화면 코드에 URL 문자열을 쓰지 않는다)
package com.mnu.hospital.api;

import com.mnu.hospital.BuildConfig;

import java.util.concurrent.TimeUnit;

import okhttp3.OkHttpClient;
import okhttp3.Request;
import retrofit2.Retrofit;
import retrofit2.converter.gson.GsonConverterFactory;

public final class ApiClient {
    private static Retrofit retrofit;

    private ApiClient() {
    }

    public static <T> T create(Class<T> service) {
        return retrofit().create(service);
    }

    private static synchronized Retrofit retrofit() {
        if (retrofit == null) {
            OkHttpClient http = new OkHttpClient.Builder()
                    .connectTimeout(10, TimeUnit.SECONDS)
                    .readTimeout(15, TimeUnit.SECONDS)
                    .addInterceptor(chain -> {
                        Request request = chain.request();
                        String token = TokenStore.getToken();
                        if (token != null) {
                            request = request.newBuilder()
                                    .header("Authorization", "Bearer " + token)
                                    .build();
                        }
                        return chain.proceed(request);
                    })
                    .build();
            retrofit = new Retrofit.Builder()
                    .baseUrl(BuildConfig.SERVER_URL)
                    .client(http)
                    .addConverterFactory(GsonConverterFactory.create())
                    .build();
        }
        return retrofit;
    }
}
