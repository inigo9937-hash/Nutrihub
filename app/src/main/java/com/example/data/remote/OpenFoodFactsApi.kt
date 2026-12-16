package com.example.data.remote

import com.squareup.moshi.Moshi
import com.squareup.moshi.kotlin.reflect.KotlinJsonAdapterFactory
import okhttp3.OkHttpClient
import okhttp3.logging.HttpLoggingInterceptor
import retrofit2.Retrofit
import retrofit2.converter.moshi.MoshiConverterFactory
import retrofit2.http.GET
import retrofit2.http.Path
import retrofit2.http.Query
import java.util.concurrent.TimeUnit

interface OpenFoodFactsApi {

  @GET("api/v2/product/{barcode}.json")
  suspend fun getProductByBarcode(
    @Path("barcode") barcode: String,
    @Query("fields") fields: String = PRODUCT_FIELDS,
  ): ProductResponseDto

  @GET("cgi/search.pl")
  suspend fun searchProducts(
    @Query("search_terms") query: String,
    @Query("search_simple") searchSimple: Int = 1,
    @Query("action") action: String = "process",
    @Query("json") json: Int = 1,
    @Query("page_size") pageSize: Int = 15,
    @Query("fields") fields: String = PRODUCT_FIELDS,
  ): SearchResponseDto

  @GET("api/v2/search")
  suspend fun searchHealthyInCategory(
    @Query("categories_tags") categoryTag: String,
    @Query("sort_by") sortBy: String = "nutriscore_score",
    @Query("page_size") pageSize: Int = 24,
    @Query("fields") fields: String = PRODUCT_FIELDS,
  ): SearchResponseDto

  companion object {
    private const val BASE_URL = "https://world.openfoodfacts.org/"
    const val PRODUCT_FIELDS =
      "code,product_name,product_name_es,brands,quantity,image_front_url,image_front_small_url," +
        "nutriscore_grade,nova_group,ecoscore_grade,ingredients_text,ingredients_text_es," +
        "additives_tags,allergens_tags,traces_tags,ingredients_analysis_tags,labels_tags,categories_tags," +
        "nutrient_levels,nutriments"

    fun create(): OpenFoodFactsApi {
      val logging =
        HttpLoggingInterceptor().apply {
          level = HttpLoggingInterceptor.Level.BASIC
        }
      val client =
        OkHttpClient.Builder()
          .connectTimeout(15, TimeUnit.SECONDS)
          .readTimeout(20, TimeUnit.SECONDS)
          .addInterceptor { chain ->
            val req =
              chain
                .request()
                .newBuilder()
                .header("User-Agent", "NutriCata/1.0 (Android; contact@nutricata.app)")
                .build()
            chain.proceed(req)
          }
          .addInterceptor(logging)
          .build()

      val moshi =
        Moshi.Builder()
          .addLast(KotlinJsonAdapterFactory())
          .build()

      return Retrofit.Builder()
        .baseUrl(BASE_URL)
        .client(client)
        .addConverterFactory(MoshiConverterFactory.create(moshi))
        .build()
        .create(OpenFoodFactsApi::class.java)
    }
  }
}
