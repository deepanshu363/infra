def call(Map config = [:]) {
    // 1. Validation
    def buildProfile = config.buildProfile
    if (!buildProfile) {
        error "[PDSVAL] Error: 'buildProfile' object is required."
    }

    // 2. Configuration
    String toolRepo     = config.toolRepo     ?: "trellix-utilities/ToolsDetector"
    String toolBranch   = config.toolBranch   ?: "main"
    String gitInstance  = config.gitInstance  ?: "trellix"
    String toolDir      = "pdsval_analyzer_tool"
    
    // We check env.TARGET_FILE (absolute path) first, then config, then default
    String targetScript = env.TARGET_FILE ?: (config.targetScript ?: "Jenkinsfile")

    stage('PDSVAL Pipeline Analysis') {
        script {
            echo "--- [PDSVAL] Starting Analysis ---"

            // A. Download Tool
            buildProfile.addGIT([
                instance: gitInstance,
                project:  toolRepo,
                branch:   toolBranch,
                target:   toolDir
            ])

            // B. Run Analysis using the explicit Python binary if provided
            sh """
                # 1. Determine which Python to use
                # Use PY_EXE if it exists (pointing to our 3.8 download), 
                # otherwise fallback to system python3, then python.
                if [ -n "${env.PY_EXE}" ]; then
                    PY_CMD="${env.PY_EXE}"
                elif command -v python3 &> /dev/null; then
                    PY_CMD=python3
                else
                    PY_CMD=python
                fi
                
                echo "[PDSVAL] Python Binary: \$PY_CMD"
                \$PY_CMD --version
                echo "[PDSVAL] Target File: ${targetScript}"

                # 2. Run the analyzer
                # Note: We use the absolute path for targetScript to avoid directory issues
                \$PY_CMD ${toolDir}/scripts/recursive_analyzer.py "${targetScript}" \
                    --recursive \
                    --auto \
                    --log-file pipeline_analysis.log
            """

            // C. Archive
            archiveArtifacts artifacts: '*.html, *.json, *.log', allowEmptyArchive: true
        }
    }
}

return this
