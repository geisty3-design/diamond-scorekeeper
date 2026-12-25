package com.chadgeist.diamondscorekeeper.wear

import com.google.android.gms.wearable.ChannelClient
import com.google.android.gms.wearable.DataEvent
import com.google.android.gms.wearable.DataEventBuffer
import com.google.android.gms.wearable.DataMapItem
import com.google.android.gms.wearable.MessageEvent
import com.google.android.gms.wearable.WearableListenerService

class WearDataListenerService : WearableListenerService() {

    override fun onDataChanged(dataEvents: DataEventBuffer) {
        for (event in dataEvents) {
            if (event.type == DataEvent.TYPE_CHANGED && event.dataItem.uri.path == WearStateStore.PATH_STATE) {
                val json = DataMapItem.fromDataItem(event.dataItem).dataMap.getString("json")
                if (!json.isNullOrBlank()) {
                    WearStateStore.onPhoneStateJson(applicationContext, json)
                }
            }
        }
    }

    override fun onMessageReceived(messageEvent: MessageEvent) {
        if (messageEvent.path == WearStateStore.PATH_STATE) {
            val json = runCatching { String(messageEvent.data, Charsets.UTF_8) }.getOrDefault("")
            if (json.isNotBlank()) {
                WearStateStore.onPhoneStateJson(applicationContext, json)
            }
        }
    }

    override fun onChannelOpened(channel: ChannelClient.Channel) {
        if (channel.path == WearOtaUpdater.PATH_WATCH_APK_OTA) {
            WearOtaUpdater.receiveBluetoothApkStream(applicationContext, channel)
        }
    }
}
