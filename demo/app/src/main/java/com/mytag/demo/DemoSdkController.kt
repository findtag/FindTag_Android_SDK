package com.mytag.demo

import android.content.Context
import com.mytag.sdk.TagIntegrationMode
import com.mytag.sdk.TagSdk
import com.mytag.sdk.TagSdkConfig
import com.mytag.sdk.TagDeviceKey
import com.mytag.sdk.TagError

/** Demo-only session state. A customer app should keep these values in its own application layer. */
object DemoSdkController {
    var mode: TagIntegrationMode? = null
        private set

    var selectedDeviceKey: TagDeviceKey? = null
        private set

    @Synchronized
    fun initialize(context: Context): TagError? {
        if (mode == TagIntegrationMode.OFFICIAL) return null
        if (mode != null) TagSdk.release()

        selectedDeviceKey = null
        val error = TagSdk.initialize(
            context.applicationContext,
            TagSdkConfig(integrationMode = TagIntegrationMode.OFFICIAL)
        )
        if (error == null) mode = TagIntegrationMode.OFFICIAL
        return error
    }

    @Synchronized
    fun selectDeviceKey(deviceKey: TagDeviceKey?) {
        selectedDeviceKey = deviceKey
    }

    @Synchronized
    fun reset() {
        if (mode != null) TagSdk.logout()
        TagSdk.release()
        mode = null
        selectedDeviceKey = null
    }
}
