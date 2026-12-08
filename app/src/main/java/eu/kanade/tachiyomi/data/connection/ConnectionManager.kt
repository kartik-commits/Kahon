package eu.kanade.tachiyomi.data.connection

import dev.zacsweers.metro.AppScope
import dev.zacsweers.metro.Inject
import dev.zacsweers.metro.SingleIn
import eu.kanade.domain.connection.service.ConnectionPreferences
import eu.kanade.tachiyomi.data.connection.discord.Discord
import eu.kanade.tachiyomi.network.NetworkHelper

@Inject
@SingleIn(AppScope::class)
class ConnectionManager(
    connectionPreferences: ConnectionPreferences,
    networkHelper: NetworkHelper,
) {

    companion object {
        const val DISCORD = 201L
    }

    val discord = Discord(DISCORD, connectionPreferences, networkHelper)

    val services: List<BaseConnection> = listOf(discord)
}
