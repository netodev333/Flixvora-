package com.flixvora.ui.player

import android.net.Uri
import androidx.media3.datasource.BaseDataSource
import androidx.media3.datasource.DataSource
import androidx.media3.datasource.DataSpec
import com.flixvora.data.castle.CastleNetworkClient

/**
 * Castle expands short preview playlists into a full one and keeps the bytes in memory.
 * ExoPlayer and the downloader must read that copy instead of asking the CDN for the
 * preview again, otherwise a title plays a few seconds and stops.
 */
class CastlePlaylistDataSourceFactory(
    private val fallbackFactory: DataSource.Factory,
) : DataSource.Factory {
    override fun createDataSource(): DataSource =
        CastlePlaylistDataSource(fallbackFactory.createDataSource())
}

private class CastlePlaylistDataSource(
    private val fallback: DataSource,
) : BaseDataSource(true) {

    private var playlist: ByteArray? = null
    private var position = 0
    private var opened = false
    private var uri: Uri? = null

    override fun open(dataSpec: DataSpec): Long {
        transferInitializing(dataSpec)
        uri = dataSpec.uri
        val cached = CastleNetworkClient.getInMemoryPlaylist(dataSpec.uri.toString())
        return if (cached != null) {
            playlist = cached
            position = 0
            opened = true
            transferStarted(dataSpec)
            cached.size.toLong()
        } else {
            playlist = null
            val length = fallback.open(dataSpec)
            opened = true
            transferStarted(dataSpec)
            length
        }
    }

    override fun read(buffer: ByteArray, offset: Int, length: Int): Int {
        val data = playlist
        if (data != null) {
            if (position >= data.size) return -1
            val count = minOf(length, data.size - position)
            System.arraycopy(data, position, buffer, offset, count)
            position += count
            bytesTransferred(count)
            return count
        }
        val count = fallback.read(buffer, offset, length)
        if (count > 0) bytesTransferred(count)
        return count
    }

    override fun getUri(): Uri? = uri

    override fun close() {
        playlist = null
        position = 0
        if (opened) {
            opened = false
            transferEnded()
        }
        fallback.close()
    }

}
