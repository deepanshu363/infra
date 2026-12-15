/**
 * This pipeline is used to upload the console log file from a build to Artifactory,
 * with the uploadConsoleLog step of the orbit-log-uploader plugin.
 * Upload failures are reported into Radar.
 * The parameters are defined in jcasc/admin-jobs.yaml.
 */

println 'Checking for empty parameters...'
assert params.ArtifactoryUrl : "Required parameter 'ArtifactoryUrl' is empty."
assert params.BuildNumber : "Required parameter 'BuildNumber' is empty."
assert params.BuildRecordId : "Required parameter 'BuildRecordId' is empty."
assert params.CredentialId : "Required parameter 'CredentialId' is empty."
assert params.JobName : "Required parameter 'JobName' is empty."

timestamps {
  try {
    uploadConsoleLog(
      job: params.JobName,
      build: params.BuildNumber.toInteger(),
      url: params.ArtifactoryUrl,
      credentialsId: params.CredentialId,
    )
  } catch (Throwable e) {
    orbit.buildRecordId(params.BuildRecordId)
    radar.addBuildLog('Error', 'Console_log_upload', 'Console log upload', 'Artifactory', e.message, 'artifactory-error', 'dependency')
    throw e
  }
}
