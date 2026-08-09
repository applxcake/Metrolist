package com.metrolist.android.playback.sabr

import android.net.Uri
import androidx.media3.datasource.DataSource
import androidx.media3.datasource.DataSpec
import androidx.media3.datasource.TransferListener

class PlaybackDataSource(
    private val directDataSource: DataSource,
    private val sabrDataSource: DataSource,
    private val shouldUseSabr: (Uri) -> Boolean,
) : DataSource {
    private var activeDataSource: DataSource? = null

    override fun addTransferListener(transferListener: TransferListener) {
        directDataSource.addTransferListener(transferListener)
        sabrDataSource.addTransferListener(transferListener)
    }

    override fun open(dataSpec: DataSpec): Long {
        check(activeDataSource == null) { "Data source is already open" }
        return (if (shouldUseSabr(dataSpec.uri)) sabrDataSource else directDataSource)
            .also { activeDataSource = it }
            .open(dataSpec)
    }

    override fun read(
        buffer: ByteArray,
        offset: Int,
        length: Int,
    ): Int = checkNotNull(activeDataSource) { "Data source is not open" }.read(buffer, offset, length)

    override fun getUri(): Uri? = activeDataSource?.uri

    override fun getResponseHeaders(): Map<String, List<String>> = activeDataSource?.responseHeaders.orEmpty()

    override fun close() {
        try {
            activeDataSource?.close()
        } finally {
            activeDataSource = null
        }
    }

    class Factory(
        private val directFactory: DataSource.Factory,
        private val sabrFactory: DataSource.Factory,
        private val shouldUseSabr: (Uri) -> Boolean,
    ) : DataSource.Factory {
        override fun createDataSource(): DataSource =
            PlaybackDataSource(
                directDataSource = directFactory.createDataSource(),
                sabrDataSource = sabrFactory.createDataSource(),
                shouldUseSabr = shouldUseSabr,
            )
    }
}
