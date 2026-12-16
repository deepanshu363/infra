package com.mcafee.mis.aasdk.os.provision.gcp

import com.google.cloud.compute.v1.AttachedDisk
import com.google.cloud.compute.v1.Image
import groovy.json.JsonSlurper
import org.apache.commons.lang.StringUtils
import org.gradle.internal.impldep.com.google.api.client.googleapis.json.GoogleJsonResponseException

public class GCPHelper {

    // GCP exceptions don't have a clean error message. The only way to see the actual error, is to print e.getCause()?.cause. And even that is going to give you a JSON Object mixed some some surrounding text.
    static String getExceptionError(Exception e) {
//        try {
//            String errorMsg = parseGCPErrorMessages("${e.getCause()?.cause}")
//            if(!StringUtils.isEmpty(errorMsg)) {
//                return errorMsg
//            }
//        } catch(Exception innerException) {
//            int derp = 5
//        }
        return e.getCause()?.cause?.message
    }

    // Thanks Hopper
    static String parseGCPErrorMessages(String fullError) {
        try {
            // Split on '{' and take everything from the first '{' onwards
            String[] parts = fullError.split('\\{', 2)

            if (parts.length < 2) {
                return  "Unknown error"
            }

            // Reconstruct the JSON by adding back the '{' we split on
            String jsonString = '{' + parts[1]

            // Parse the JSON
            def jsonSlurper = new JsonSlurper()
            def errorResponse = jsonSlurper.parseText(jsonString)

            // Extract the error message from the errors array
            if (errorResponse?.error?.errors && errorResponse.error.errors.size() > 0) {
                return errorResponse.error.errors[0].message
            }

            // Fallback to main error message
            if (errorResponse?.error?.message) {
                return errorResponse.error.message
            }

            return "Unknown GCP error"

        } catch (Exception e) {
            return "Failed to parse error: ${e.getMessage()}"
        }
    }

    static List<Image> filterImagesByLabelKey(List<Image> images, String labelKey) {
        List<Image> overrideLabelImages = new ArrayList<Image>()
        images.each { image ->
            Map<String, String> imageLabels = image.getLabelsMap()
            if (imageLabels.size() != 0) {
                if(imageLabels.containsKey(labelKey)){
                    overrideLabelImages.add(image)
                }
            }
        }
        return overrideLabelImages
    }

    static List<Image> filterImagesByLabelKeyValue(List<Image> images, String labelKey, String labelValue) {
        List<Image> overrideLabelImages = new ArrayList<Image>()
        images.each { image ->
            Map<String, String> imageLabels = image.getLabelsMap()
            if (imageLabels.size() != 0) {
                if(imageLabels.containsKey(labelKey) && imageLabels.get(labelKey).contains(labelValue)){
                    overrideLabelImages.add(image)
                }
            }
        }
        return overrideLabelImages
    }

    static String getDiskNameFromAttachedDisk(AttachedDisk disk) {
        String source = disk.getSource()
        return source.substring(source.lastIndexOf("/") + 1)
    }

    static String getMachineTypeName(String machineType) {
        if (!machineType) {
            return machineType
        }

        if (machineType.contains("/")) {
            return machineType.substring(machineType.lastIndexOf("/") + 1)
        }

        return machineType
    }
}
