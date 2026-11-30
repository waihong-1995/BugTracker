package com.example.bugtracker

import retrofit2.Retrofit
import retrofit2.converter.gson.GsonConverterFactory

object SupabaseClient {

    val api: SupabaseApi by lazy {

        Retrofit.Builder()
            .baseUrl(SupabaseConfig.BASE_URL)
            .addConverterFactory(
                GsonConverterFactory.create()
            )
            .build()
            .create(SupabaseApi::class.java)
    }
}
