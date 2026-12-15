package com.example.inspectionlab4.data.model

import com.example.inspectionlab4.data.db.InspectionRecord

data class PendingIssueSummary(
    val rootRecord: InspectionRecord,
    val latestRecord: InspectionRecord,
    val recheckCount: Int,
)

/**
 * 异常复查链状态机与待复查队列聚合工具：
 *  - 每条异常链以 rootIssueId ?: id 作为唯一 issueKey；
 *  - 重复复查时仅依据链上最新一条记录的状态判定是否继续留在待复查列表，防止同一问题重复刷屏。
 */
object IssueTracker {
    fun computePendingIssues(records: List<InspectionRecord>): List<PendingIssueSummary> {
        val grouped = records.mapNotNull { record ->
            val issueKey = record.rootIssueId
                ?: if (record.resultType == InspectionResultType.ABNORMAL.name) record.id else null
            issueKey?.let { it to record }
        }.groupBy(keySelector = { it.first }, valueTransform = { it.second })

        return grouped.values
            .mapNotNull { entries ->
                val chain = entries.sortedWith(compareBy<InspectionRecord> { it.recordedAt }.thenBy { it.id })
                val root = chain.first()
                val latest = chain.last()
                if (!isIssuePending(chain)) {
                    null
                } else {
                    PendingIssueSummary(
                        rootRecord = root,
                        latestRecord = latest,
                        recheckCount = (chain.size - 1).coerceAtLeast(0),
                    )
                }
            }
            .sortedWith(
                compareByDescending<PendingIssueSummary> { it.latestRecord.recordedAt }
                    .thenByDescending { it.latestRecord.id },
            )
    }

    fun latestResultByTaskId(records: List<InspectionRecord>): Map<String, InspectionResultType> {
        val sorted = records.sortedWith(
            compareByDescending<InspectionRecord> { it.recordedAt }.thenByDescending { it.id },
        )
        val result = LinkedHashMap<String, InspectionResultType>()
        for (record in sorted) {
            if (record.taskId !in result) {
                result[record.taskId] = record.resultType.toResultType()
            }
        }
        return result
    }

    fun isIssuePending(chain: List<InspectionRecord>): Boolean {
        val last = chain.lastOrNull() ?: return false
        return last.resultType == InspectionResultType.ABNORMAL.name ||
            last.resultType == InspectionResultType.RECHECK_STILL_ABNORMAL.name
    }
}
