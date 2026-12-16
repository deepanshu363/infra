def buildProfile = new org.mcafee.orbitbuild()
env.BUILDVERSION = 'ci'
env.ARTIFACTORY_REPOSITORY_OVERRIDE = 'isecg-test-appbuild-local/ci'

// Allow user to over-ride the log level
properties([parameters([string(defaultValue: "1", name: "DEBUGLEVEL")])])

buildnode('orbit-image-builder') {
    prebuild {
        // Checkout source code
        buildProfile.checkoutBuildSHA('.')
    }
    compile {
        // Compile and test
        sh "./build.sh ci"
    }
}
