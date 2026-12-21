package com.fusioncore.app.shared.game

import android.app.Activity
import android.os.Build
import android.os.PowerManager
import android.os.Process
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import timber.log.Timber
import java.io.File

/**
 * Squeezes more speed out of the device while a game runs. Apps cannot change CPU clocks without root, so this
 * does what is allowed: asks the OS for sustained (non-throttled) performance and raises the scheduling
 * priority of the busiest threads of the game process (emulation, rendering), whatever LibretroDroid names them.
 */
class GamePerformanceBooster(
    private val activity: Activity,
    private val scope: CoroutineScope,
) {
    private var job: Job? = null
    private val boosted = HashSet<Int>()

    fun start() {
        if (job != null) return
        enableSustainedPerformance()
        runCatching { Process.setThreadPriority(Process.THREAD_PRIORITY_DISPLAY) }

        job =
            scope.launch(Dispatchers.Default) {
                // Threads appear while the game loads: scan often at first, then occasionally.
                var round = 0
                while (isActive) {
                    boostBusiestThreads()
                    delay(if (round++ < 6) 2_000L else 15_000L)
                }
            }
    }

    fun stop() {
        job?.cancel()
        job = null
        if (Build.VERSION.SDK_INT >= 24) {
            runCatching { activity.window.setSustainedPerformanceMode(false) }
        }
    }

    private fun enableSustainedPerformance() {
        if (Build.VERSION.SDK_INT < 24) return
        runCatching {
            val pm = activity.getSystemService(PowerManager::class.java)
            if (pm?.isSustainedPerformanceModeSupported == true) {
                activity.window.setSustainedPerformanceMode(true)
                Timber.i("Sustained performance mode enabled")
            }
        }
    }

    private suspend fun boostBusiestThreads() {
        val first = sampleCpuTicks()
        delay(SAMPLE_MS)
        val second = sampleCpuTicks()

        val busy =
            second.mapNotNull { (tid, ticks) ->
                val delta = ticks - (first[tid] ?: return@mapNotNull null)
                if (delta >= MIN_TICKS) tid to delta else null
            }.sortedByDescending { it.second }.take(MAX_BOOSTED)

        busy.forEach { (tid, _) ->
            if (boosted.add(tid)) {
                runCatching { Process.setThreadPriority(tid, Process.THREAD_PRIORITY_URGENT_DISPLAY) }
                    .onSuccess { Timber.i("Boosted thread $tid (${threadName(tid)})") }
            }
        }
    }

    private fun sampleCpuTicks(): Map<Int, Long> =
        File("/proc/self/task").listFiles().orEmpty().mapNotNull { dir ->
            val tid = dir.name.toIntOrNull() ?: return@mapNotNull null
            runCatching {
                // /proc/<pid>/task/<tid>/stat: the name is in parentheses and may contain spaces.
                val stat = File(dir, "stat").readText()
                val fields = stat.substringAfterLast(')').trim().split(' ')
                tid to (fields[11].toLong() + fields[12].toLong()) // utime + stime
            }.getOrNull()
        }.toMap()

    private fun threadName(tid: Int) = runCatching { File("/proc/self/task/$tid/comm").readText().trim() }.getOrDefault("?")

    companion object {
        private const val SAMPLE_MS = 1_000L
        private const val MIN_TICKS = 15L // ~15% of one core over one second (USER_HZ = 100)
        private const val MAX_BOOSTED = 4
    }
}
