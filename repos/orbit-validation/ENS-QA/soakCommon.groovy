import groovy.json.JsonOutput
import java.net.URL
import groovy.json.JsonSlurperClassic

def download_artifact(Map arg) {
    log.debug(arg)
    String project, component, componentVersion
    String milestone, targetLocation
    String useExactMilestone
    String buildNumber, packageNumber, packageType
    String jobType
    String artifactType
    boolean flat, recursive
    Map dependencyDetails = utils.convertMapValuesToTypeString(arg)

    // Account for the usage of product instead of project
    if (dependencyDetails.product && !dependencyDetails.project) {
        dependencyDetails.project = dependencyDetails.product
    }

    // Mandatory params
    assert !utils.isNullOrEmptyString(dependencyDetails.project):
            "ERROR: project value is empty."
    assert !utils.isNullOrEmptyString(dependencyDetails.component):
            "ERROR: component value is empty."
    assert !utils.isNullOrEmptyString(dependencyDetails.componentVersion):
            "ERROR: componentVersion value is empty."

    // Assign to method variables
    project = dependencyDetails.project.replaceAll('_', ' ')
    component = dependencyDetails.component
    componentVersion = dependencyDetails.componentVersion

    // Optional params which require default values
    useExactMilestone = utils.isNullOrEmptyString(dependencyDetails.useExactMilestone) ? "true" :
            dependencyDetails.useExactMilestone

    targetLocation = utils.isNullOrEmptyString(dependencyDetails.targetLocation) ? env.WORKSPACE :
            dependencyDetails.targetLocation

    milestone = utils.isNullOrEmptyString(dependencyDetails.milestone) ? 'BUILD PASSED' :
            dependencyDetails.milestone.toUpperCase()

    jobType = utils.isNullOrEmptyString(dependencyDetails.jobType) ? 'Build' :
            dependencyDetails.jobType

    buildNumber = utils.isNullOrEmptyString(dependencyDetails.buildNumber) ? "" :
            dependencyDetails.buildNumber

    packageNumber = utils.isNullOrEmptyString(dependencyDetails.packageNumber) ? "" :
            dependencyDetails.packageNumber

    packageType = utils.isNullOrEmptyString(dependencyDetails.packageType) ? "" :
            dependencyDetails.packageType

    artifactType = utils.isNullOrEmptyString(dependencyDetails.artifactType) ? "" :
            dependencyDetails.artifactType
     files = !(dependencyDetails.files) ? "**" : dependencyDetails.files

    flat = true
    if (arg.containsKey('flat')) {
        flat = !!arg.flat
    }
    recursive = true
    if (arg.containsKey('recursive')) {
        recursive = !!arg.recursive
    }

    // Error if package number provided but job type is of type build
    if (jobType.toUpperCase() == 'BUILD' && packageNumber != ""){
        error "${env.STAGE_NAME} - Please check jenkinsfile and orbitbuild.addOrbit() groovydocs," +
                " a package number was provided with a job of type build. These parameters can not " +
                "be used together, as build jobs do not contain package numbers."
    }

    // Build override
    if (dependencyDetails.buildOverride) {
        log.info("Build override detected for ${dependencyDetails.project}: ${dependencyDetails.buildOverride}")

        Map orbitBuildOverride = utils.splitOrbitOverride(dependencyDetails.buildOverride)
        componentVersion = orbitBuildOverride.component ?: componentVersion
        buildNumber = orbitBuildOverride.build ?: buildNumber
        packageNumber = orbitBuildOverride.package ?: ''
        useExactMilestone = false
        log.info("Using componentVersion ${componentVersion}" +
                "\nbuildNumber ${buildNumber}" +
                "\npackageNumber ${packageNumber}")
    }

    if (dependencyDetails.get("buildNumber")?.contains('.') &&
            dependencyDetails.jobType?.toUpperCase() == 'BUILD') {
        error " addOrbit() - " +
                "Attempting to search for an Orbit job of type 'build' with a build number " +
                "that contains an embedded package number or an invalid character '.'"
    }

    def response=null
    def apiUrl = 'https://radar.orbit.corp.entsec.com:8080/v1/api/Build/BuildSearchByType'
    def parameters = [
                productName: project,
                componentName: component,
                componentVersion: componentVersion,
                buildNumber: buildNumber,
                type: jobType,
                packageNumber: packageNumber,
                useExactMilestone: useExactMilestone
    ]

// Open a connection to the URL
def authToken = getProdTOken()
response = fetchDataFromUrl(apiUrl, authToken, parameters)

// Parse the JSON response using JsonSlurperClassic
def jsonData
try {
    jsonData = new JsonSlurperClassic().parseText(response)
} catch (Exception e) {
    // Handle JSON parsing error
    println "Error parsing JSON response: $e"
    return null
}

// Extract ArtifactoryURL
def artifactoryURL = jsonData?.ArtifactoryURL
def result = "{BUILDNUMBER=${jsonData?.BuildNumber}, VERSION=${jsonData?.BuildSystemVersion}, PACKAGENUMBER=${jsonData?.PackageNumber}}"

// Print the result
println "ArtifactoryURL: ${artifactoryURL}"
def extractedPath = artifactoryURL?.minus("https://artifactory.trellix.com/artifactory/")
println extractedPath
def addArtifactoryReturnvalue=null
// Call a function passing the extracted path and target location
if (extractedPath) {
    callAddArtifactory(extractedPath, targetLocation,files)
}
return result
}

def getProdTOken(){
cmdUsername=null
cmdPassword=null
def api_url = 'https://radar.orbit.corp.entsec.com:8080/v1/api/membership/authenticate'
withCredentials([usernamePassword(credentialsId: 'pdsval_test', passwordVariable: 'pwd', usernameVariable: 'username')]) {
						cmdUsername=username
						cmdPassword=pwd
                        println "yeaaa"
						}
def json_body = [
    username: cmdUsername,
    password: cmdPassword
]

// Convert JSON body to string
def json_string = JsonOutput.toJson(json_body)

// Open a connection
def connection = new URL(api_url).openConnection()
connection.setRequestMethod("POST")
connection.setRequestProperty("Content-Type", "application/json")
connection.setDoOutput(true)
def writer
try {
    writer = new OutputStreamWriter(connection.getOutputStream(), "UTF-8")
    writer.write(json_string)
} finally {
    if (writer != null) {
        writer.flush()
        writer.close()
    }
}
response=null
// Get the response
def responseCode = connection.getResponseCode()
if (responseCode == 200) {
    // Read the response
try {
        response = connection.getInputStream().text
        println "Response: $response"
    } finally {
        // Close the connection to release resources
        connection.disconnect()
    }    
} else {
     String text = connection.getErrorStream().text
        connection = null
        throw new Exception(text)
}

def parsedResponse = new JsonSlurperClassic().parseText(response)

// Extract the token
def token = parsedResponse.Token
connection=null
return token

}

def callAddArtifactory(String root,String targetLocation,String files){
    println "coming hereee"
    filesString=files
    def fileList = []
        if (filesString == "**") {
            fileList = ["**"]
        } else {
            fileList = filesString.split(',').collect { it.trim() }
        }
        println fileList
    buildProfile.addArtifactory([
                root  : root,
                target: targetLocation,
                files: fileList
        ])
}
@NonCPS
def fetchDataFromUrl(def apiUrl, def authToken, def parameters) {
    // Build the query string
    def queryString = parameters.collect { key, value -> "$key=${URLEncoder.encode(value, 'UTF-8')}" }.join('&')

    // Construct the URL with the query string
    def fullUrl = "${apiUrl}?${queryString}"

    // Open a connection to the URL
    def connection = new URL(fullUrl).openConnection()

    // Set the request properties, including the Authorization header
    connection.setRequestProperty("Authorization", "Bearer $authToken")

    // Set other connection properties if needed
    connection.setConnectTimeout(10000)
    connection.setReadTimeout(10000)
    // connection.setUseCaches(true)
    // connection.setAllowUserInteraction(false)

    // Get the response
    def response = connection.getInputStream().text

    println "Response: $response"

    return response
}
return this
