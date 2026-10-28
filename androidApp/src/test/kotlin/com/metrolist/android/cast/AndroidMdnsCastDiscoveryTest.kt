package com.metrolist.android.cast

import android.net.nsd.NsdManager
import android.net.nsd.NsdServiceInfo
import android.os.Looper
import com.metrolist.shared.cast.CastDevice
import com.metrolist.shared.cast.CastError
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment
import org.robolectric.Shadows.shadowOf
import org.robolectric.annotation.Config
import java.net.InetAddress
import java.time.Duration

@RunWith(RobolectricTestRunner::class)
@Config(manifest = Config.NONE, sdk = [34])
class AndroidMdnsCastDiscoveryTest {
    @Test
    fun discoveryFailuresRetryTwiceThenReportAndStoppedSessionsDoNotRetry() {
        val context = RuntimeEnvironment.getApplication()
        val nsd = shadowOf(context.getSystemService(NsdManager::class.java))
        val main = shadowOf(Looper.getMainLooper())
        val discovery = AndroidMdnsCastDiscovery(context)
        val errors = mutableListOf<CastError>()
        discovery.start({}, {}, errors::add)
        main.idle()
        repeat(3) { attempt ->
            nsd
                .getDiscoveryListeners("_fcast._tcp.")
                .orEmpty()
                .single()
                .onStartDiscoveryFailed("_fcast._tcp.", NsdManager.FAILURE_INTERNAL_ERROR)
            main.idle()
            if (attempt < 2) {
                assertTrue(errors.isEmpty())
                main.idleFor(Duration.ofSeconds(1))
            }
        }
        assertEquals(listOf(CastError.DISCOVERY_FAILED), errors)
        discovery.stop()
        main.idle()
        discovery.start({}, {}, errors::add)
        main.idle()
        nsd
            .getDiscoveryListeners("_fcast._tcp.")
            .orEmpty()
            .single()
            .onStartDiscoveryFailed("_fcast._tcp.", NsdManager.FAILURE_INTERNAL_ERROR)
        main.idle()
        discovery.stop()
        main.idleFor(Duration.ofSeconds(2))
        assertTrue(nsd.getDiscoveryListeners("_fcast._tcp.").orEmpty().isEmpty())
        assertEquals(1, errors.size)
    }

    @Test
    fun backgroundCallbacksAreSerializedAndOldSessionsCannotAffectRestart() {
        val context = RuntimeEnvironment.getApplication()
        val nsd = shadowOf(context.getSystemService(NsdManager::class.java))
        val main = shadowOf(Looper.getMainLooper())
        val discovery = AndroidMdnsCastDiscovery(context)
        val found = mutableListOf<CastDevice>()
        val lost = mutableListOf<String>()

        fun background(action: () -> Unit) {
            Thread(action).apply {
                start()
                join()
            }
        }
        background { discovery.start({ found += it }, { lost += it }) }
        main.idle()
        val old = nsd.getDiscoveryListeners("_fcast._tcp.").orEmpty().single()
        val service =
            NsdServiceInfo().apply {
                serviceName = "Living room"
                serviceType = "_fcast._tcp."
                hostAddresses = listOf(InetAddress.getLoopbackAddress())
                port = 46899
            }
        background { old.onServiceFound(service) }
        assertTrue(nsd.getResolveListeners(service).orEmpty().isEmpty())
        main.idle()
        val staleResolution = nsd.getResolveListeners(service).orEmpty().single()
        background {
            discovery.stop()
            discovery.start({ found += it }, { lost += it })
        }
        main.idle()
        val current = nsd.getDiscoveryListeners("_fcast._tcp.").orEmpty().single()
        background {
            old.onServiceFound(service)
            old.onServiceLost(service)
            staleResolution.onServiceResolved(service)
            current.onServiceFound(service)
        }
        main.idle()
        assertTrue(found.isEmpty())
        assertTrue(lost.isEmpty())
        val newResolution = nsd.getResolveListeners(service).orEmpty().last()
        background {
            staleResolution.onResolveFailed(service, 0)
            current.onServiceFound(service)
        }
        main.idle()
        assertEquals(2, nsd.getResolveListeners(service).orEmpty().size)
        background { newResolution.onServiceResolved(service) }
        main.idle()
        assertEquals(1, found.size)
        assertEquals(3, nsd.getResolveListeners(service).orEmpty().size)
        background { discovery.stop() }
        main.idle()
    }
}
