/* ---------------------------------------------------------------------------
 *  PDSBUIL-3468 — Radar boolean-checkbox test harness
 *
 *  Bug: true/false (boolean) params don't behave on the Radar build page.
 *    (1) Groovy `defaultValue: true` is NOT honored on the Radar build page
 *        (e.g. isOnPremBuild defaults true in code but renders UNCHECKED).
 *    (2) The triggered build gets `true` regardless of the checkbox state.
 *
 *  This job declares a spread of booleans (defaults true AND false, plus the
 *  ticket's exact `isOnPremBuild`) and logs, for each one:
 *      code default   vs   params.<name> (what the build received)   vs   env.<name>
 *  so you can line up: Radar page checkbox  ->  code default  ->  built value.
 *
 *  How to test in Radar:
 *    1. Run once so the parameter definitions register (properties() below).
 *    2. Open the Radar build page: confirm each checkbox's INITIAL state matches
 *       its code default column printed below (bug #1 = mismatch here).
 *    3. Trigger with checkboxes toggled various ways; read the "RECEIVED" block
 *       in the console and confirm params.<name> matches what you selected
 *       (bug #2 = build shows true no matter what you unchecked).
 *
 *  Scripted + env.BUILDVERSION top-level + no @Library (Orbit conventions).
 *  Runs on a fast Linux node — the node does nothing but echo, the point is the
 *  Radar param round-trip, not the OS.
 * -------------------------------------------------------------------------*/

env.BUILDVERSION       = '1.0.0'
env.ORBIT_TEST_JOB     = 'true'
env.skipECM            = 'true'
env.EMAILONLYONFAILURE = 'true'
env.DEBUGLEVEL         = '4'

properties([
    parameters([
        booleanParam(name: 'isOnPremBuild',    defaultValue: true,  description: 'PDSBUIL-3468 repro — code default TRUE; Radar should render CHECKED'),
        booleanParam(name: 'boolDefaultTrue',  defaultValue: true,  description: 'Code default TRUE  -> Radar should render CHECKED'),
        booleanParam(name: 'boolDefaultFalse', defaultValue: false, description: 'Code default FALSE -> Radar should render UNCHECKED'),
        booleanParam(name: 'enableFeatureX',   defaultValue: true,  description: 'Code default TRUE  -> Radar should render CHECKED'),
        booleanParam(name: 'skipStepY',        defaultValue: false, description: 'Code default FALSE -> Radar should render UNCHECKED'),
        string(name: 'buildNodeLabel', defaultValue: 'rhel81_latest', description: 'Jenkins node label'),
    ])
])

// name -> documented code default, so the console self-describes the expected state.
BOOL_DEFAULTS = [
    isOnPremBuild   : true,
    boolDefaultTrue : true,
    boolDefaultFalse: false,
    enableFeatureX  : true,
    skipStepY       : false,
]

buildnode(params.buildNodeLabel ?: 'rhel81_latest') {
    stage('Boolean param diagnostics') {
        echo '================ PDSBUIL-3468 boolean param round-trip ================'
        echo '  name              | code-default | RECEIVED params.<n> | type    | env.<n>'
        echo '  ------------------+--------------+---------------------+---------+--------'
        BOOL_DEFAULTS.each { name, codeDefault ->
            def received = params[name]
            String type  = (received instanceof Boolean) ? 'Boolean'
                         : (received == null ? 'null' : received.getClass().simpleName)
            String envVal = env."${name}"
            echo "  ${name.padRight(17)} | ${(codeDefault.toString()).padRight(12)} | " +
                 "${(received.toString()).padRight(19)} | ${type.padRight(7)} | ${envVal}"
        }
        echo '======================================================================'
        echo "  full params map as the build sees it:"
        echo "    ${params}"
        echo '  Bug #1 check: on the Radar build page, does each checkbox INITIAL state'
        echo '               match the code-default column above?'
        echo '  Bug #2 check: does RECEIVED match what you actually selected before triggering?'
        echo '======================================================================'
    }
}
