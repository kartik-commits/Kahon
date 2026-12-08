package eu.kanade.tachiyomi.data.connection.discord

import android.graphics.Color
import eu.kanade.domain.connection.service.ConnectionPreferences
import eu.kanade.tachiyomi.data.connection.BaseConnection
import eu.kanade.tachiyomi.network.NetworkHelper
import mihon.icons.simpleicons.Discord
import mihon.icons.simpleicons.SimpleIcons

class Discord(
    id: Long,
    connectionPreferences: ConnectionPreferences,
    networkHelper: NetworkHelper,
) : BaseConnection(id, "Discord", connectionPreferences, networkHelper) {
    override fun getLogo() = SimpleIcons.Discord

    override fun getLogoColor() = Color.rgb(88, 101, 242)

    override val isLoggedIn: Boolean
        get() = getUsername().isNotEmpty() &&
            getPassword().isNotEmpty()
}
