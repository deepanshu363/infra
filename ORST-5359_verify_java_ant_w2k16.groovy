/* ----------------------------------------------------------------------------
 *  ORST-5359 — verify Java 11 + Apache Ant 1.10.17 install on the MOVE node
 *
 *  The ticket (Sheamus Roche, 2026-06-23; promoted to PROD/GCP 2026-07-16)
 *  installed the tools here on node w2k16-latest-orbit:
 *      Ant  1.10.17 -> C:\Tools\ANT_1.10.17
 *      Java 11      -> C:\Tools\Java\11
 *
 *  This probe confirms both paths + their executables exist and prints the
 *  reported versions. It also dumps the folder tree, because the last (never
 *  answered) comment on the ticket is a "ANT_HOME is set incorrectly or ant
 *  could not be located" failure — that almost always means the archive
 *  extracted into a NESTED subfolder (e.g. ...\ANT_1.10.17\apache-ant-1.10.17\
 *  bin\ant.bat), so %ANT_HOME%\bin\ant.bat isn't where it's expected.
 *
 *  MUST run on PROD (jenkins.orbit.corp.entsec.com): w2k16_latest is RETIRED
 *  in QA — QA CDA returns 404 "CDA Machine not found" at createPod, so the
 *  build dies during provisioning before any stage. The tools were installed
 *  on the PROD node anyway. Do NOT trigger without explicit user OK (PROD).
 * --------------------------------------------------------------------------*/

buildProfile = new org.mcafee.orbitbuild()

env.DEBUGLEVEL       = '4'
env.EMAIL_ON_STARTED = true
env.BUILDVERSION     = '1.0.0'
env.ORBIT_TEST_JOB   = 'true'

// --- expected locations from ORST-5359 -------------------------------------
def ANT_HOME_EXP = 'C:\\Tools\\ANT_1.10.17'
def JAVA_HOME_EXP = 'C:\\Tools\\Java\\11'
def ANT_BAT  = ANT_HOME_EXP  + '\\bin\\ant.bat'
def JAVA_EXE = JAVA_HOME_EXP + '\\bin\\java.exe'

buildnode('w2k16_latest') {

    packaging() {

        echo '================ ORST-5359 tool-presence probe ================'

        // ---- 0. node baseline env, BEFORE we set anything --------------------
        // Reproduces the state Tharun's build saw. Key questions:
        //   * Is there a stale machine-level ANT_HOME (note ANT_194 also on disk)?
        //   * Is JAVA_HOME set at all?
        //   * Where does a BARE `ant` resolve on PATH (old 1.9.4? nothing?)
        echo '[probe] node baseline (what a build inherits before any env override):'
        // returnStatus: `where` returns 1 when a tool is absent — without this the
        // leaked errorlevel fails the whole bat step. This is a diagnostic, never fatal.
        bat(returnStatus: true, script: """
            echo ANT_HOME=%ANT_HOME%
            echo JAVA_HOME=%JAVA_HOME%
            where ant 2>nul || echo   [not on PATH] ant
            where ant.bat 2>nul || echo   [not on PATH] ant.bat
            echo PATH=%PATH%
            exit /b 0
        """)

        // ---- 0b. reproduce Tharun's exact ORST-5359 setup -------------------
        // He set ONLY env.ANT_HOME (pipeline level), no JAVA_HOME, and hit
        // "ANT_HOME is set incorrectly or ant could not be located". Mirror it:
        // set env.ANT_HOME the same way, DON'T set JAVA_HOME, call BARE `ant`.
        // returnStatus so a failure here doesn't abort the rest of the probe.
        env.ANT_HOME = 'C:\\Tools\\ANT_1.10.17'
        echo "[probe] repro: env.ANT_HOME=${env.ANT_HOME}, JAVA_HOME left as-is, bare `ant -version`:"
        int reproRc = bat(returnStatus: true, script: 'ant -version')
        echo "[probe] repro bare-ant exit = ${reproRc}  (non-zero reproduces the ticket error)"

        // ---- 1. dump what's actually on disk (diagnoses the ANT_HOME error) ----
        echo '[probe] directory listing (reveals any nested extract folder):'
        bat(returnStatus: true, script: """
            echo === C:\\Tools ===
            dir /b \"C:\\Tools\" 2>nul || echo   [MISSING] C:\\Tools
            echo === ${ANT_HOME_EXP} ===
            dir /b \"${ANT_HOME_EXP}\" 2>nul || echo   [MISSING] ${ANT_HOME_EXP}
            echo === ${ANT_HOME_EXP}\\bin ===
            dir /b \"${ANT_HOME_EXP}\\bin\" 2>nul || echo   [MISSING] ${ANT_HOME_EXP}\\bin
            echo === ${JAVA_HOME_EXP} ===
            dir /b \"${JAVA_HOME_EXP}\" 2>nul || echo   [MISSING] ${JAVA_HOME_EXP}
            echo === ${JAVA_HOME_EXP}\\bin ===
            dir /b \"${JAVA_HOME_EXP}\\bin\" 2>nul || echo   [MISSING] ${JAVA_HOME_EXP}\\bin
            exit /b 0
        """)

        // ---- 2. presence checks via Groovy fileExists (absolute paths) ----
        boolean antDirOk  = fileExists(ANT_HOME_EXP)
        boolean antBatOk  = fileExists(ANT_BAT)
        boolean javaDirOk = fileExists(JAVA_HOME_EXP)
        boolean javaExeOk = fileExists(JAVA_EXE)

        // ---- 3. version output (only if the binary is present) ----
        int javaVerRc = -1
        if (javaExeOk) {
            echo "[probe] ${JAVA_EXE} -version :"
            javaVerRc = bat(returnStatus: true, script: "\"${JAVA_EXE}\" -version")
        } else {
            echo "[probe] SKIP java -version — java.exe not found at expected path"
        }

        int antVerRc = -1
        if (antBatOk) {
            echo "[probe] ${ANT_BAT} -version  (with ANT_HOME + JAVA_HOME set) :"
            // JAVA_HOME must be set for ant.bat to locate a JVM — this is the
            // exact condition that tripped the ticket's last comment.
            antVerRc = bat(returnStatus: true, script: """
                set \"JAVA_HOME=${JAVA_HOME_EXP}\"
                set \"ANT_HOME=${ANT_HOME_EXP}\"
                \"${ANT_BAT}\" -version
            """)
        } else {
            echo "[probe] SKIP ant -version — ant.bat not found at expected path"
        }

        // ---- 4. verdict ----
        echo '================ ORST-5359 verdict ================'
        echo "Ant  home  ${ANT_HOME_EXP}      present : ${antDirOk}"
        echo "Ant  bat   ${ANT_BAT}  present : ${antBatOk}  (version exit=${antVerRc}; 0=ran)"
        echo "Java home  ${JAVA_HOME_EXP}         present : ${javaDirOk}"
        echo "Java exe   ${JAVA_EXE} present : ${javaExeOk}  (version exit=${javaVerRc}; 0=ran)"
        echo "(Confirm the printed banners read 'Apache Ant 1.10.17' and Java '11' above.)"
        echo '=================================================='

        if (!antBatOk || !javaExeOk) {
            error("ORST-5359 NOT satisfied on this node — missing: " +
                  (antBatOk  ? '' : "[${ANT_BAT}] ") +
                  (javaExeOk ? '' : "[${JAVA_EXE}]") +
                  ". Check the directory listing above for a nested extract folder.")
        }
        if (antVerRc != 0 || javaVerRc != 0) {
            error("ORST-5359 — a binary exists but failed to run (ant rc=${antVerRc}, " +
                  "java rc=${javaVerRc}). Likely ANT_HOME/JAVA_HOME layout mismatch.")
        }
        echo 'ORST-5359 SATISFIED — Java 11 and Apache Ant 1.10.17 both present and runnable.'
    }
}
