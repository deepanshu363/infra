def buildProfile = new org.mcafee.orbitbuild()
env.BUILDVERSION = '0.0.0'
env.DEBUGLEVEL = 4
env.ORBIT_TEST_JOB = true

node('ubuntu2404') {
    parallel([
        'linux_edge_cases': {
            stage('linux') {
                node('ubuntu2404') {
                    checkout scm
                    
                    // ========================================================
                    // QA TEST: PDSBUIL-3555 (String vs List handling)
                    // QA TEST: PDSBUIL-3586 (Artifact Overwrite / Collisions)
                    // ========================================================
                    
                    echo "--- LINUX RUN 1: Testing String Input ---"
                    bullseye(
                        covFile: 'covfile-linux-string.cov',
                        sourceDir: "${env.WORKSPACE}/GeneralTesting", // <-- UPDATED PATH
                        buildCmd: 'echo ZZZ; which g++; echo $PATH; g++ main.cpp -o main;',
                        filesToBackup: 'main.cpp',
                        testFileToRun: './main', // Passing as a traditional String
                        coverageType: 'Linux-StringRun',
                    )

                    echo "--- LINUX RUN 2: Testing List Input & Collision Fix ---"
                    bullseye(
                        covFile: 'covfile-linux-list.cov', 
                        sourceDir: "${env.WORKSPACE}/GeneralTesting", // <-- UPDATED PATH
                        buildCmd: 'echo ZZZ; which g++; echo $PATH; g++ main.cpp -o main;',
                        filesToBackup: 'main.cpp',
                        testFileToRun: ['./main', 'echo "Testing List Iteration"'], // Passing as a List
                        coverageType: 'Linux-ListRun',
                    )
                }
            }
        },
        'macos_path_and_exclusions': {
            stage('macos') {
                node('osx12p66-x14-unifiedendpoint-orbit') {
                    checkout scm
                    
                    // ========================================================
                    // QA TEST: PDSBUIL-3555 (MacOS Path Injection & Exclusions)
                    // ========================================================
                    
                    // Print the PATH before Bullseye so you can compare it in the logs
                    sh 'echo "Base PATH before Bullseye injects macOS paths: $PATH"'
                    
                    // Create a dummy exclusions file INSIDE the new directory so covselect finds it
                    sh 'mkdir -p GeneralTesting && touch GeneralTesting/dummy-exclusions.txt'

                    bullseye(
                        covFile: 'covfile-macos.cov',
                        sourceDir: "${env.WORKSPACE}/GeneralTesting", // <-- UPDATED PATH
                        buildCmd: 'clang++ main.cpp -o main',
                        filesToBackup: 'main.cpp',
                        testFileToRun: './main',
                        exclusionsFile: 'dummy-exclusions.txt', // Triggers the exclusion code path
                        coverageType: 'Macos',
                    )
                }
            }
        },
        'windows_standard': {
            stage('windows') {
                node('w2k16-orbit') {
                    checkout scm
                    
                    // ========================================================
                    // QA TEST: Ensuring cross-platform OS paths don't break Windows
                    // ========================================================
                    
                    bullseye(
                        covFile: 'covfile-windows.cov',
                        sourceDir: "${env.WORKSPACE}/GeneralTesting", // <-- UPDATED PATH
                        buildCmd: 'build.cmd',
                        filesToBackup: 'main.cpp',
                        testFileToRun: ['main.exe'], // Testing a 1-item List on Windows
                        coverageType: 'Windows',
                    )
                }
            }
        },
    ])
}
