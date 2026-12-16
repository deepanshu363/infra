package com.mcafee.orbit.Coverage

import spock.lang.Specification

class CoverageTest extends Specification {

    def "can parse bullseye xml for coverage metrics"(def xml, def expected) {
        setup:
        def coverage = new Bullseye()
        when:
        def actual = coverage.parse(xml)
        then:
        actual == expected
        where:
        xml | expected
        // 50% functions, 75% decisions
        '<BullseyeCoverage fn_total="10" fn_cov="5" cd_total="20" cd_cov="15" />' | [percentFunctionsCovered: 50.0, numberOfUncoveredFunctions: 5.0, percentDecisionsCovered: 75.0, numberOfUncoveredDecisions: 5.0]
        // Rounding to 2 decimal places (1/3 and 2/7)
        '<BullseyeCoverage fn_total="3" fn_cov="1" cd_total="7" cd_cov="2" />'    | [percentFunctionsCovered: 33.33, numberOfUncoveredFunctions: 2.0, percentDecisionsCovered: 28.57, numberOfUncoveredDecisions: 5.0]
        // Totals are 0
        '<BullseyeCoverage fn_total="0" fn_cov="0" cd_total="0" cd_cov="0" />'    | [percentFunctionsCovered: 0.0, numberOfUncoveredFunctions: 0.0, percentDecisionsCovered: 0.0, numberOfUncoveredDecisions: 0.0]
        // 100% full coverage
        '<BullseyeCoverage fn_total="10" fn_cov="10" cd_total="5" cd_cov="5" />'  | [percentFunctionsCovered: 100.0, numberOfUncoveredFunctions: 0.0, percentDecisionsCovered: 100.0, numberOfUncoveredDecisions: 0.0]
    }
}
