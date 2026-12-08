package eu.kanade.tachiyomi.data.connection

import androidx.annotation.CallSuper
import eu.kanade.domain.connection.service.ConnectionPreferences
import eu.kanade.tachiyomi.network.NetworkHelper
import okhttp3.OkHttpClient

abstract class BaseConnection(
    override val id: Long,
    override val name: String,
    private val connectionPreferences: ConnectionPreferences,
    private val networkHelper: NetworkHelper,
) : Connection {

    override val client: OkHttpClient
        get() = networkHelper.client

    override suspend fun login(username: String, password: String) {
        // Not Needed
    }

    @CallSuper
    override fun logout() {
        connectionPreferences.setConnectionCredentials(this, "", "")
        connectionPreferences.connectionToken(this).set("")
    }

    override fun getUsername() = connectionPreferences.connectionUsername(this).get()

    override fun getPassword() = connectionPreferences.connectionPassword(this).get()

    override fun saveCredentials(username: String, password: String) {
        connectionPreferences.setConnectionCredentials(this, username, password)
    }
}
