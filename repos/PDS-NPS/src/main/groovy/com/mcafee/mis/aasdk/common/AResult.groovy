package com.mcafee.mis.aasdk.common

import com.mcafee.mis.aasdk.common.result.ResultBase
import groovy.json.JsonParserType
import groovy.json.JsonSlurper
import groovy.transform.ToString
import org.apache.http.client.methods.CloseableHttpResponse
import org.apache.http.util.EntityUtils

import java.nio.charset.Charset

/**
 * Created by jnorman on 6/21/2016.
 */
@ToString(includeSuperProperties = true, excludes = ["suggestedFatal"])
class AResult extends ResultBase {
    public Constants.RESULT_TYPE ResultType = Constants.RESULT_TYPE.ERROR
    int httpStatusCode = -1
    int PID = -1
    int StartTime = -1
    public String OutputFile = ""
    public boolean Finished = false
    Integer exitCode = null
    public String DumpFile = ""
    Constants.FATAL_MESSAGE suggestedFatal = null

    AResult() {
    }

    AResult(CloseableHttpResponse response) {
        httpStatusCode = response.getStatusLine().getStatusCode()
        if(httpStatusCode == 200) {
            ResultType = Constants.RESULT_TYPE.SUCCESS
        }
        setMessage(ResultType.desc)
        setSuccess(ResultType == Constants.RESULT_TYPE.SUCCESS)

        String jsonLine = null
        String tempResult = EntityUtils.toString(response.getEntity(), Charset.forName("UTF-8"))
        tempResult.eachLine {line ->
            if(line.startsWith("{")) {
                jsonLine = line.replace('\\','\\\\')
            } else if(null != line) {
                if(null == result)
                    result = ""
                result += line
            }
        }

        //{"PID": 1172 ,"StartTime": 1481005204, "OutputFile": "c:\\nra\\1172_1481005204.log", "Finished": false}
        if(null != jsonLine) {
            def jsonObj
            JsonSlurper json = new JsonSlurper(type: JsonParserType.LAX)
            try {
                jsonObj = json.parseText(jsonLine)
                if('PID' in jsonObj)
                    PID = Integer.parseInt(jsonObj.PID.toString())
                if('StartTime' in jsonObj)
                    StartTime = Integer.parseInt(jsonObj.StartTime.toString())
                if('OutputFile' in jsonObj)
                    OutputFile = jsonObj.OutputFile.toString()
                if('result' in jsonObj)
                    result = jsonObj.result.toString()
                if('Finished' in jsonObj)
                    Finished = jsonObj.Finished
                if('ReturnCode' in jsonObj)
                    exitCode = jsonObj.ReturnCode
                if('DumpFile' in jsonObj)
                    DumpFile = jsonObj.DumpFile
            } catch(e) {
                throw new Exception("Exception parsing ${jsonLine} as Json: ${e}")
            }
        }
    }

    AResult(Constants.RESULT_TYPE resultType, String message, Object result) {
        super(resultType == Constants.RESULT_TYPE.SUCCESS, message, result)
        ResultType = resultType
    }

    Constants.RESULT_TYPE getResultType() {
        return ResultType
    }

    String getOutputFile() {
        return OutputFile
    }

    boolean getFinished() {
        return Finished
    }

    String getStdOut() {
        try {
            return result.toString()
        } catch(Exception ignore) {
            return null
        }
    }

    String getStdErr() {
        try {
            return result.toString()
        } catch(Exception ignore) {
            return null
        }
    }
    Integer getExitCode() {
        if(null != exitCode)
            return exitCode
        try {
            if(httpStatusCode == 200) {
                return Integer.parseInt("0")
            } else {
                return Integer.parseInt("-1")
            }
        } catch(Exception ignore) {
            return Integer.parseInt("-1")
        }
    }

    int getPID() {
        return PID
    }

    int getStartTime() {
        return StartTime
    }

}