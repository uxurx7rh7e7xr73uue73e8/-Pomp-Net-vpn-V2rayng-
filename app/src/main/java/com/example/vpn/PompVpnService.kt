package com.example.vpn

import android.content.Context
import android.content.Intent
import android.os.Build
import com.example.data.model.VpnSessionState
import kotlinx.coroutines.flow.StateFlow

/**
 * PompVpnService extends XrayVpnService, providing backward-compatibility for
 * components while utilizing the complete Xray-core TUN interface implementation.
 */
class PompVpnService : XrayVpnService() {

    companion object {
        const val ACTION_CONNECT = XrayVpnService.ACTION_CONNECT
        const val ACTION_DISCONNECT = XrayVpnService.ACTION_DISCONNECT
        const val EXTRA_SERVER_ID = XrayVpnService.EXTRA_SERVER_ID

        val sessionState: StateFlow<VpnSessionState> = XrayVpnService.sessionState

        fun startVpn(context: Context, serverId: Long) {
            XrayVpnService.startVpn(context, serverId)
        }

        fun stopVpn(context: Context) {
            XrayVpnService.stopVpn(context)
        }
    }
}
