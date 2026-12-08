package eu.kanade.tachiyomi.data.connection

import androidx.annotation.CallSuper
import androidx.annotation.ColorInt
import androidx.compose.ui.graphics.vector.ImageVector
import okhttp3.OkHttpClient

interface Connection {

    val id: Long

    val name: String

    val client: OkHttpClient

    fun getLogo(): ImageVector

    @ColorInt
    fun getLogoColor(): Int

    suspend fun login(username: String, password: String)

    @CallSuper
    fun logout()

    val isLoggedIn: Boolean

    fun getUsername(): String

    fun getPassword(): String

    fun saveCredentials(username: String, password: String)
}
