package com.example.inspectionlab4

import com.example.inspectionlab4.data.db.InspectionRecord
import com.example.inspectionlab4.data.model.InspectionResultType
import com.example.inspectionlab4.data.model.IssueTracker
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class IssueTrackerTest {
    private fun record(
        id: Long,
        taskId: String = "A203-T001",
        resultType: InspectionResultType,
        rootIssueId: Long? = null,
        parentRecordId: Long? = null,
        recordedAt: Long = id * 1000L,
    ) = InspectionRecord(
        id = id,
        taskId = taskId,
        deviceName = "投影仪",
        location = "A203",
        inspectorName = "何志恒",
        recordedAt = recordedAt,
        resultType = resultType.name,
        rootIssueId = rootIssueId,
        parentRecordId = parentRecordId,
    )

    @Test
    fun standaloneNormalRecordIsExcludedFromPendingIssues() {
        val pending = IssueTracker.computePendingIssues(
            listOf(record(id = 1, resultType = InspectionResultType.NORMAL)),
        )
        assertTrue(pending.isEmpty())
    }

    @Test
    fun singleAbnormalRecordAppearsOnceWithZeroRechecks() {
        val abnormal = record(id = 10, resultType = InspectionResultType.ABNORMAL)
        val pending = IssueTracker.computePendingIssues(listOf(abnormal))
        assertEquals(1, pending.size)
        assertEquals(10L, pending[0].rootRecord.id)
        assertEquals(10L, pending[0].latestRecord.id)
        assertEquals(0, pending[0].recheckCount)
    }

    @Test
    fun repeatedStillAbnormalRechecksDoNotDuplicatePendingIssue() {
        val chain = listOf(
            record(id = 1, resultType = InspectionResultType.ABNORMAL),
            record(id = 2, resultType = InspectionResultType.RECHECK_STILL_ABNORMAL, rootIssueId = 1, parentRecordId = 1),
            record(id = 3, resultType = InspectionResultType.RECHECK_STILL_ABNORMAL, rootIssueId = 1, parentRecordId = 2),
        )
        val pending = IssueTracker.computePendingIssues(chain)
        assertEquals(1, pending.size)
        assertEquals(1L, pending[0].rootRecord.id)
        assertEquals(3L, pending[0].latestRecord.id)
        assertEquals(2, pending[0].recheckCount)
        assertTrue(IssueTracker.isIssuePending(chain))
    }

    @Test
    fun resolvedRecheckRemovesIssueAndUpdatesLatestTaskResult() {
        val chain = listOf(
            record(id = 1, taskId = "A203-T001", resultType = InspectionResultType.ABNORMAL),
            record(id = 2, taskId = "A203-T001", resultType = InspectionResultType.RECHECK_STILL_ABNORMAL, rootIssueId = 1, parentRecordId = 1),
            record(id = 3, taskId = "A203-T001", resultType = InspectionResultType.RECHECK_RESOLVED, rootIssueId = 1, parentRecordId = 2),
        )
        assertTrue(IssueTracker.computePendingIssues(chain).isEmpty())
        assertFalse(IssueTracker.isIssuePending(chain))
        val latestMap = IssueTracker.latestResultByTaskId(chain)
        assertEquals(InspectionResultType.RECHECK_RESOLVED, latestMap["A203-T001"])
    }

    @Test
    fun independentAbnormalRootsOnSameTaskTrackSeparately() {
        val records = listOf(
            record(id = 1, taskId = "A203-T002", resultType = InspectionResultType.ABNORMAL),
            record(id = 2, taskId = "A203-T002", resultType = InspectionResultType.RECHECK_RESOLVED, rootIssueId = 1, parentRecordId = 1),
            record(id = 5, taskId = "A203-T002", resultType = InspectionResultType.ABNORMAL),
        )
        val pending = IssueTracker.computePendingIssues(records)
        assertEquals(1, pending.size)
        assertEquals(5L, pending[0].rootRecord.id)
        assertEquals(InspectionResultType.ABNORMAL, IssueTracker.latestResultByTaskId(records)["A203-T002"])
    }
}
