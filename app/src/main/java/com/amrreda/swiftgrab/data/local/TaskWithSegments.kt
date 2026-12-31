package com.amrreda.swiftgrab.data.local

import androidx.room.Embedded
import androidx.room.Relation

data class TaskWithSegments(
    @Embedded val task: DownloadTaskEntity,
    @Relation(
        parentColumn = "id",
        entityColumn = "taskId"
    )
    val segments: List<DownloadSegmentEntity>
) {
    val sortedSegments: List<DownloadSegmentEntity>
        get() = segments.sortedBy { it.segmentIndex }
}
