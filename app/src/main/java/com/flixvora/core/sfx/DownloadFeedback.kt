package com.flixvora.core.sfx

import com.flixvora.data.DownloadStatus
import com.flixvora.data.DownloadTask

/**
 * Turns two download snapshots into the sounds that belong between them. The download service
 * pushes a snapshot per chunk, so "finished" is a transition, not a state: a list that already
 * holds a completed task at launch must not announce it again.
 */
object DownloadFeedback {

    fun events(previous: List<DownloadTask>, next: List<DownloadTask>): List<Sfx> {
        if (previous.isEmpty()) return emptyList()
        val before = previous.associateBy { it.id }
        return next.mapNotNull { task ->
            val old = before[task.id] ?: return@mapNotNull null
            when {
                old.status != DownloadStatus.COMPLETED && task.status == DownloadStatus.COMPLETED ->
                    Sfx.DOWNLOAD_DONE
                old.status != DownloadStatus.FAILED && task.status == DownloadStatus.FAILED ->
                    Sfx.DOWNLOAD_FAILED
                else -> null
            }
        }
    }
}
