def buildProfile = new org.mcafee.orbitbuild()
env.BUILDVERSION = "0.0.0"
env.DEBUGLEVEL = 1
env.ARTIFACTORY_REPOSITORY_OVERRIDE = 'orbit-repo-local/qwietai'

properties([
    buildDiscarder(logRotator(artifactDaysToKeepStr: '7', artifactNumToKeepStr: '', daysToKeepStr: '', numToKeepStr: '')),
    pipelineTriggers([cron("H */12 * * *")]),
])

node('ubuntu2404') {
  prebuild {
    log.info("Starting Job to Download latest ShiftLeft Installers/Files to files.orbit.corp.entsec.com")
  }
  delivery {
    def host = "files.orbit.corp.entsec.com"
    sh "ssh-keyscan $host >> /home/orbit/.ssh/known_hosts"
    sshagent(['fileshare_ssh']) {
      sh """
        ssh root@${host} bash -s << 'EOF'
        set -e
        echo "Downloading ShiftLeft files..."
        curl -o /var/data/files/qwietai/windows/tmp-sl-latest-windows-x64.zip https://cdn.shiftleft.io/download/sl-latest-windows-x64.zip
        curl -o /var/data/files/qwietai/unix/tmp-sl https://cdn.shiftleft.io/download/sl

        echo "Moving old Windows binary..."
        mv -f /var/data/files/qwietai/windows/sl-latest-windows-x64.zip /var/data/files/qwietai/windows/old/sl-latest-windows-x64.zip || true
        mv -f /var/data/files/qwietai/windows/tmp-sl-latest-windows-x64.zip /var/data/files/qwietai/windows/sl-latest-windows-x64.zip

        echo "Moving old Unix binary..."
        mv -f /var/data/files/qwietai/unix/sl /var/data/files/qwietai/unix/old/sl || true
        mv -f /var/data/files/qwietai/unix/tmp-sl /var/data/files/qwietai/unix/sl
        echo "Done"
      """
    }
  }
}
