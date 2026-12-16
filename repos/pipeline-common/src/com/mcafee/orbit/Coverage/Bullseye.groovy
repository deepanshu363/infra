package com.mcafee.orbit.Coverage

import com.cloudbees.groovy.cps.NonCPS

/**
 * Bullseye coverage parser
 */
class Bullseye {
    /**
    * Parses the bullseye XML to calculate coverage percentages.
    *
    * @param xml The raw XML string from the report.
    * @return A map containing the function coverage and decision coverage.
    */
    @NonCPS
    static def parse(def xml) {
        def tests = new XmlSlurper().parseText(xml)
        // Function Metrics
        def fnTotal = tests.@fn_total.text() as double
        def fnCov = tests.@fn_cov.text() as double
        def percentFunctionsCovered = (fnTotal > 0) ? ((fnCov / fnTotal) * 100).round(2) : 0.00
        def numberOfUncoveredFunctions = fnTotal - fnCov
        // Decision Metrics
        def cdTotal = tests.@cd_total.text() as double
        def cdCov = tests.@cd_cov.text() as double
        def percentDecisionsCovered = (cdTotal > 0) ? ((cdCov / cdTotal) * 100).round(2) : 0.00
        def numberOfUncoveredDecisions = cdTotal - cdCov
        return [
            percentFunctionsCovered: percentFunctionsCovered,
            numberOfUncoveredFunctions: numberOfUncoveredFunctions,
            percentDecisionsCovered: percentDecisionsCovered,
            numberOfUncoveredDecisions: numberOfUncoveredDecisions,
        ]
    }
}
