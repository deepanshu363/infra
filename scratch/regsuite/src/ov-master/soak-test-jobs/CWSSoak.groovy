#!Groovy

/* *************************************************************************************************
   Basic Orbit Jenkinsfile Template
   Job Type: Default
   *************************************************************************************************
*/

// Create an Orbit build object [Mandatory]
buildProfile = new org.mcafee.orbitbuild()

env.OrbitUseProdDependencies = true
env.skipECM = true 
env.DEBUGLEVEL=4
env.ARTIFACTORY_REPOSITORY_OVERRIDE = "ORBIT_TEST-local/CWSSoak"
env.ORBIT_TEST_JOB = true

env.BUILDVERSION="1.0.0"
String sqsbuildno = null		
String sqsversionno = null		
String iambuildno = null		
String iamversionno = null		
String loggerbuildno = null		
String loggerversionno = null

properties(
        [
                // Parameters block - Handles the user defined parameters in the Jenkins UI.
                parameters(
                        [
                                //TODO: Replace this builNodeLabel with the build node chosen.
                                string(defaultValue: "w2k12_latest", description: "Project Build Node Label", name: "projNodeLabel"),
                                
                                //MESSAGING SERVICE version override		
				string(defaultValue: "1.0.0,5", description: "MESSAGING SERVICE version override in orbit format(eg. 0.0.0,10). If left blank, latest successful build will be taken from orbit", name:"MESSSERV_VER"),		
				//MESSAGING SERVICE version override		
				string(defaultValue: "1.0.0,5", description: "IAM SERVICE version override in orbit format(eg. 0.0.0,10). If left blank, latest successful build will be taken from orbit", name:"IAM_VER"),		
				//MESSAGING SERVICE version override		
				string(defaultValue: "1.0.0,5", description: "Logger library version override in orbit format(eg. 0.0.0,10). If left blank, latest successful build will be taken from orbit", name:"LOGGER_VER"),
                                
                                //TODO: Remove SkipUnitTests param.
                                //booleanParam(defaultValue:false, description: "Added temporarily to skip unit tests with build.", name: "SkipUnitTests"  ),
                                //TODO: Change default branch to master.
                                string(defaultValue: "f11ff7e774787a2433032bf053a0707ab48b59c7", description: "Branch to build (Default:master)", name: "BranchOverride"),
                                string(defaultValue: "all", description: "Maven project specific profile", name:"MavenProfile"),
                                //booleanParam(defaultValue: true, description: "Build with coverity analysis enabled", name:"CoverityBuild")
                        ]),
                // Job triggers (Using cron, run every day @midnight i.e. 0 0 * * *)
                /*pipelineTriggers([
                    cron("@midnight")
                ]),*/
                // Discard old Jobs
                // See https://github.com/jenkinsci/jenkins/blob/master/core/src/main/java/hudson/tasks/LogRotator.java#L53
                buildDiscarder(
                        logRotator(
                                artifactDaysToKeepStr: '2',
                                artifactNumToKeepStr: '1',
                                daysToKeepStr: '5',
                                numToKeepStr: '2'
                        )
                )
        ]
)

/* *************************************************************************************************
   Execute your Job on an Orbit build node "OrbitBuildNodeName" [Mandatory]
   buildnode() replaces the standard Jenkins node() method
   See https://confluence-lvs.prod.mcafee.com/pages/viewpage.action?spaceKey=ORBIT&title=Orbit+Build+Node+Label+Definitions
   *************************************************************************************************
*/
buildnode(params.projNodeLabel) {
    /* *********************************************************************************************
       PREBUILD STAGE [Mandatory]
       Orbit creates Radar record, creates BOM record & sends "Build Started"
       milestone status to Radar & updates Job stage status in Radar
       Executes the closure body
       *********************************************************************************************
    */

    env.SWIDFILE = env.WORKSPACE + "\\CWS-SyncDBService.swidtag"

    prebuild() {

        println "Prebuild stage"
        
        String branchOverride = params.BranchOverride
        println "Adding GIT repository"
        buildProfile.addGIT([
                project: "/newco/CWS-SyncDBService",
                branch: params.BranchOverride,
                server: "ssh://git@github-lvs.corpzone.internalzone.com"
         ])

	println "Download Messaging service jar   " + params.MESSSERV_VER		
        def sqsbuild = buildProfile.addOrbit([					
           buildOverride   : params.MESSSERV_VER,           		
           project         : "cws-mvisioncloud",		
           projectVersion  : env.BUILDVERSION,		
           component       : "CWS-MessagingSrv",		
           componentVersion: env.BUILDVERSION,		
           files: "CWS-SQS-*.jar",		
           targetLocation  : "${env.WORKSPACE}\\src\\main\\resources\\lib\\"		
       ])		
			
	def iambuild = buildProfile.addOrbit([					
           buildOverride   : "1.0.0,4",           		
           project         : "cws-mvisioncloud",		
           projectVersion  : env.BUILDVERSION,		
           component       : "CWS-IAM",		
           componentVersion: env.BUILDVERSION,		
           files: "CWS-IAM-*.jar",		
           targetLocation  : "${env.WORKSPACE}\\src\\main\\resources\\lib\\"		
       ])		
			
	def loggerbuild = buildProfile.addOrbit([					
           buildOverride   : "1.0.0,6",           		
           project         : "cws-mvisioncloud",		
           projectVersion  : env.BUILDVERSION,		
           component       : "CWS-LOGGING",		
           componentVersion: env.BUILDVERSION,		
           files: "CWS-LoggingLibrary-*.jar",		
           targetLocation  : "${env.WORKSPACE}\\src\\main\\resources\\lib\\"		
       ])		
	  		
	sqsbuildno=sqsbuild.BUILDNUMBER		
	sqsversionno=sqsbuild.VERSION		
	iambuildno=iambuild.BUILDNUMBER		
	iamversionno=iambuild.VERSION		
	loggerbuildno=loggerbuild.BUILDNUMBER		
	loggerversionno=loggerbuild.VERSION		
    sqsbuildBuildNo = sqsbuild.VERSION+"."+sqsbuild.BUILDNUMBER		

    }

    /* *********************************************************************************************
       COMPILE STAGE
       Orbit creates the SWID file & updates Job stage status in Radar
       Executes the closure body
       *********************************************************************************************
    */
    compile() {
        // User can run Standard/Coverity/Bullseye builds here
        def mavenParams = ""
        def mavenOption = "clean install"
        println "compile stage"
        println "generate maven command"
        println "Build parameters"
        println String.format("\nBuildNodeLabel=%s\nSkipUnitTests=%s\nBranchOverride=%s\nMavenProfile=%s\nCoverityBuild=%s",params.BuildNodeLabel, params.SkipUnitTests, params.BranchOverride, params.MavenProfile, params.CoverityBuild)
        try {
            mavenParams = String.format(" -D build.version=%s",env.BUILDVERSION)
            mavenParams = String.format("%s -D maven.test.skip=true", mavenParams)
            
            cmd = 'mvn ' + mavenOption + ' ' + mavenParams
            String coveritybuild = "false"
			String myCustomName = "CWS-SyncDBService-${env.BUILDVERSION}-b${env.ORBIT_BUILD_NUMBER}"
			String myCustomSQSjarName = sqsversionno + "-b" + sqsbuildno +"-jar-with-dependencies.jar"		
			String myCustomIAMjarName = iamversionno + "-b" + iambuildno +"-jar-with-dependencies.jar"		
			String myCustomloggerjarName = loggerversionno + "-b" + loggerbuildno +".jar"		
			println "my CustomSQS jar Name "+myCustomSQSjarName
            simpleworkflow([
                    buildCommand  : "mvn clean cobertura:cobertura package -Dapp.name=${myCustomName} -Dapp.sqsjar=${myCustomSQSjarName} -Dapp.iamjar=${myCustomIAMjarName} -Dapp.loggerjar=${myCustomloggerjarName} --settings settings.xml",
                    enableCoverity : coveritybuild
            ])

        }
        catch (er)
        {
            error er
        }

    }

    /* *********************************************************************************************
       PREPACKAGE STAGE
       Orbit updates Job stage status in Radar
       Executes the closure body
       *********************************************************************************************
    */
   
    prepackage() {
        println "pre-package stage"
        // User will run signing & verdir here & execute post compilation steps
        //TODO VerDir scan
        //TODO Signing
        println "Signing files..."
        List filesToSign = []
        dir("${env.WORKSPACE}\\target") {
            bat 'dir'
            findFiles(glob: "*.jar")?. each  { file ->
                filesToSign.add(file.path)
                
            }
            println "filesToSign: "+filesToSign
            
        }


    }
    

    /* *********************************************************************************************
       PACKAGING STAGE
       Orbit updates Job stage status in Radar
       Executes the closure body
       *********************************************************************************************
    */
    packaging() {
        // User can copy & zip necessary files into package(s)
        //Stashing files
        println "packaging() stage"
        println "Stash output files"
        println "Workspace  :" + env.WORKSPACE
        println "Debugging: stashing CWS-SyncDBService-%s.jar"
        bat 'dir'
        dir("${env.WORKSPACE}\\target\\") {
            println "dir under target folder"
            bat 'dir'
        }
        println "Uploading zip files"
        dir("${env.WORKSPACE}\\target\\"){      	
        		utils.createZip([
	                fileName: "report.zip",
	                input   : "${env.WORKSPACE}\\target\\*"
        		])  
                        
        }
    }
    delivery() {
        // User can upload stashed artifacts to Artifactory & call Radar to publish build info
        println "delivery stage"
      
        //TODO find the unit test file and upload it.
    }
}
