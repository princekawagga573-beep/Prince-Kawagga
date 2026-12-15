package com.example.data.network

import okhttp3.OkHttpClient
import okhttp3.ResponseBody
import okhttp3.logging.HttpLoggingInterceptor
import retrofit2.http.GET
import retrofit2.http.Header
import retrofit2.http.Path
import retrofit2.http.Query
import retrofit2.http.Url
import java.util.concurrent.TimeUnit

interface MarketApiService {
    @GET("v8/finance/chart/{ticker}")
    suspend fun getYahooChart(
        @Path("ticker") ticker: String,
        @Query("interval") interval: String,
        @Query("range") range: String,
        @Header("User-Agent") userAgent: String = "Mozilla/5.0 (Linux; Android 15) ANDRAX/1.0"
    ): ResponseBody

    @GET
    suspend fun getRawUrl(
        @Url fullUrl: String,
        @Header("User-Agent") userAgent: String = "Mozilla/5.0 (Linux; Android 15) ANDRAX/1.0"
    ): ResponseBody
}

object NetworkModule {
    private val loggingInterceptor = HttpLoggingInterceptor().apply {
        level = HttpLoggingInterceptor.Level.BASIC
    }

    val okHttpClient: OkHttpClient by lazy {
        OkHttpClient.Builder()
            .connectTimeout(12, TimeUnit.SECONDS)
            .readTimeout(15, TimeUnit.SECONDS)
            .writeTimeout(12, TimeUnit.SECONDS)
            .addInterceptor(loggingInterceptor)
            .build()
    }

    val yahooRetrofit: retrofit2.Retrofit by lazy {
        retrofit2.Retrofit.Builder()
            .baseUrl("https://query1.finance.yahoo.com/")
            .client(okHttpClient)
            .build()
    }

    val marketApi: MarketApiService by lazy {
        yahooRetrofit.create(MarketApiService::class.java)
    }
}
