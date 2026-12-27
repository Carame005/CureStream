package com.curestream.mobile.di

import com.curestream.mobile.data.repository.JellyfinRepositoryImpl
import com.curestream.mobile.data.secure.SecureStore
import com.curestream.mobile.domain.repository.JellyfinRepository
import dagger.Binds
import dagger.Module
import dagger.Provides
import dagger.hilt.InstallIn
import dagger.hilt.components.SingletonComponent
import kotlinx.serialization.json.Json
import okhttp3.Interceptor
import okhttp3.OkHttpClient
import javax.inject.Singleton

@Module
@InstallIn(SingletonComponent::class)
abstract class RepositoryModule {
    @Binds
    @Singleton
    abstract fun bindRepository(impl: JellyfinRepositoryImpl): JellyfinRepository
}

@Module
@InstallIn(SingletonComponent::class)
object NetworkModule {
    @Provides
    @Singleton
    fun provideJson(): Json = Json {
        ignoreUnknownKeys = true
        isLenient = true
    }

    @Provides
    @Singleton
    fun provideOkHttp(store: SecureStore): OkHttpClient {
        val auth = Interceptor { chain ->
            val session = store.session()
            val deviceId = store.deviceId()
            val header = buildString {
                append("MediaBrowser Client=\"CureStreamAndroid\", Device=\"Android\", DeviceId=\"")
                append(deviceId)
                append("\", Version=\"0.1.0\"")
                if (!session?.token.isNullOrBlank()) {
                    append(", Token=\"")
                    append(session?.token)
                    append("\"")
                }
            }
            val request = chain.request().newBuilder()
                .header("Authorization", header)
                .build()
            chain.proceed(request)
        }
        return OkHttpClient.Builder()
            .addInterceptor(auth)
            .build()
    }
}
