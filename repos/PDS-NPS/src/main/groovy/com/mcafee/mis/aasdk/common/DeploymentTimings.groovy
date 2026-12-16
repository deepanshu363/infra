package com.mcafee.mis.aasdk.common

import com.mcafee.mis.aasdk.app.AppLayerItem

/**
 * Class for recording the timings of deployment items.
 */
class DeploymentTimings {
    private Map<Constants.TIMING_TYPE, Map<String, Long>> m_timings = [:]
    private Map<Constants.TIMING_TYPE, Map<String, Long>> m_runningTimings = [:]

    DeploymentTimings() {}

    void startTiming(Constants.TIMING_TYPE timingType, AppLayerItem ali) {
        startTiming(timingType, "${ali.artifactId}:${ali.artifactVBP}")
    }

    void startTiming(Constants.TIMING_TYPE timingType, String timingName) {
        if (null == m_runningTimings[timingType]) {
            m_runningTimings[timingType] = [:]
        }

        m_runningTimings[timingType][timingName] = System.currentTimeMillis()
    }

    Long stopTiming(Constants.TIMING_TYPE timingType, AppLayerItem ali) {
        return stopTiming(timingType, "${ali.artifactId}:${ali.artifactVBP}")
    }

    Long stopTiming(Constants.TIMING_TYPE timingType, String timingName) {
        if (null == m_timings[timingType]) {
            m_timings[timingType] = [:]
        }
        if (null == m_runningTimings.get(timingType) || null == m_runningTimings.get(timingType).get(timingName)) {
            return 0L
        }
        if (null == m_timings.get(timingType).get(timingName)) {
            m_timings[timingType][timingName] = 0L
        }
        Long timingResult = System.currentTimeMillis() - m_runningTimings.get(timingType).get(timingName)
        m_timings[timingType][timingName] += timingResult
        m_runningTimings[timingType].remove(timingName)
        return timingResult
    }

    Map<String, Long> getTimingsByType(Constants.TIMING_TYPE timingType) {
        return m_timings.get(timingType)
    }

    Long getTiming(Constants.TIMING_TYPE timingType, AppLayerItem ali) {
        return getTiming(timingType, "${ali.artifactId}:${ali.artifactVBP}")
    }

    Long getTiming(Constants.TIMING_TYPE timingType, String timingName) {
        return m_timings.get(timingType).get(timingName)
    }

    Long getTotalTimingForType(Constants.TIMING_TYPE timingType) {
        Long totalTiming = 0
        m_timings.get(timingType).each { totalTiming += it.value }
        return totalTiming
    }

    Long getTotalTiming() {
        Long totalTiming = 0
        m_timings.each { timingType ->
            m_timings.get(timingType.key).each { totalTiming += it.value }
        }
        return totalTiming
    }
}
