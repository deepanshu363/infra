// PDSBUIL-3834 - addOrbit / radar.buildSearch with a decimal (BUILD.PACKAGE) buildNumber.
// Fix: pipeline-common c74e564 (PR #763), shipped in Pipeline-common-2.42.0.
// Run by REPLAYING a build of QA ProTeTo/GeneralTesting/AddOrbitCalls (no push to orbit-validation).
buildProfile = new org.mcafee.orbitbuild()
env.BUILDVERSION = "0.0.1"
env.EMAILONLYONFAILURE = 'true'
env.ORBIT_TEST_JOB = 'true'
env.skipECM = 'true'
env.DEBUGLEVEL = '4'

def results = []
def record = { String id, boolean ok, String detail ->
    results << [id: id, ok: ok, detail: detail]
    println "${ok ? 'PASS' : 'FAIL'} [${id}] ${detail}"
}
// Expect a clean pipeline error mentioning the guard text - NOT an IndexOutOfBounds.
def expectGuardError = { String id, Closure c ->
    try {
        c()
        record(id, false, "expected guard error but call succeeded")
    } catch (Throwable e) {
        def msg = "${e.class.name}: ${e.message}"
        boolean ok = (e.message ?: '').contains('embedded package number') &&
                     !(e instanceof IndexOutOfBoundsException)
        record(id, ok, msg)
    }
}
def expectOk = { String id, Closure c, Closure check ->
    try {
        def r = c()
        println "[${id}] returned: ${r}"
        def problem = check(r)
        record(id, problem == null, problem ?: "returned ${r}")
    } catch (Throwable e) {
        record(id, false, "threw ${e.class.name}: ${e.message}")
    }
}

buildnode('mlos3_latest') {
    prebuild() {
        stage('Library version') {
            println "library.orbit.version = ${env.'library.orbit.version'}"
        }

        stage('T1 radar.buildSearch "56.1" (core bug)') {
            // Old code: buildNumber -> "56", then "56"[3..-1] => StringIndexOutOfBounds.
            expectOk('T1', {
                radar.buildSearch(projectName: 'orbit-product-testing-shared', componentName: 'products',
                        componentVersion: '10.7.5', buildNumber: '56.1', type: 'Package',
                        useExactMilestone: false)
            }, { r -> (r.BuildNumber?.toString() == '56' && r.PackageNumber?.toString() == '1') ? null :
                    "expected BuildNumber=56 PackageNumber=1, got ${r?.BuildNumber}/${r?.PackageNumber}" })
        }

        stage('T2 radar.buildSearch "8.34" (multi-digit package)') {
            expectOk('T2', {
                radar.buildSearch(projectName: 'deepanshu-tests', componentName: 's3-validation',
                        componentVersion: '10.7.0', buildNumber: '8.34', type: 'Package',
                        useExactMilestone: false)
            }, { r -> (r.BuildNumber?.toString() == '8' && r.PackageNumber?.toString() == '34') ? null :
                    "expected BuildNumber=8 PackageNumber=34, got ${r?.BuildNumber}/${r?.PackageNumber}" })
        }

        stage('T3 addOrbitPackage buildNumber "56.1"') {
            expectOk('T3', {
                buildProfile.addOrbitPackage(project: 'orbit-product-testing-shared', component: 'products',
                        componentVersion: '10.7.5', buildNumber: '56.1', targetLocation: 'T3')
            }, { r -> (r.BUILDNUMBER == '56' && r.PACKAGENUMBER == '1') ? null : "unexpected ${r}" })
        }

        stage('T4 addOrbit jobType=Package buildNumber "56.1"') {
            expectOk('T4', {
                buildProfile.addOrbit(project: 'orbit-product-testing-shared', component: 'products',
                        componentVersion: '10.7.5', buildNumber: '56.1', jobType: 'Package', targetLocation: 'T4')
            }, { r -> (r.BUILDNUMBER == '56' && r.PACKAGENUMBER == '1') ? null : "unexpected ${r}" })
        }

        stage('T5 addOrbit (no jobType) buildNumber "133.1" -> guard') {
            // Old guard read dependencyDetails.jobType (null here) and was bypassed.
            expectGuardError('T5') {
                buildProfile.addOrbit(project: 'ProTeTo', component: 'GeneralTesting',
                        componentVersion: '10.7.0', buildNumber: '133.1', targetLocation: 'T5')
            }
        }

        stage('T6 addOrbitBuild buildNumber "133.1" -> guard') {
            expectGuardError('T6') {
                buildProfile.addOrbitBuild(project: 'ProTeTo', component: 'GeneralTesting',
                        componentVersion: '10.7.0', buildNumber: '133.1', targetLocation: 'T6')
            }
        }

        stage('T7 regression: addOrbit buildNumber "133"') {
            expectOk('T7', {
                buildProfile.addOrbit(project: 'ProTeTo', component: 'GeneralTesting',
                        componentVersion: '10.7.0', buildNumber: '133', targetLocation: 'T7')
            }, { r -> r.BUILDNUMBER == '133' ? null : "unexpected ${r}" })
        }

        stage('T8 regression: addOrbitPackage 56 + packageNumber 1') {
            expectOk('T8', {
                buildProfile.addOrbitPackage(project: 'orbit-product-testing-shared', component: 'products',
                        componentVersion: '10.7.5', buildNumber: '56', packageNumber: '1', targetLocation: 'T8')
            }, { r -> (r.BUILDNUMBER == '56' && r.PACKAGENUMBER == '1') ? null : "unexpected ${r}" })
        }

        stage('Summary') {
            println "==== PDSBUIL-3834 SUMMARY ===="
            results.each { println "${it.ok ? 'PASS' : 'FAIL'} ${it.id}: ${it.detail}" }
            def failed = results.findAll { !it.ok }
            if (failed) { error "PDSBUIL-3834: ${failed.size()}/${results.size()} cases failed: ${failed*.id}" }
            println "PDSBUIL-3834: all ${results.size()} cases passed"
        }
    }
}
