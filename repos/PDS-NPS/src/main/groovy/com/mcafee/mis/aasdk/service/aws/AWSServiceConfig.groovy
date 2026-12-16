package com.mcafee.mis.aasdk.service.aws

class AWSServiceConfig {

    private String awsAccessKey
    private String awsSecretKey
    private String awsRegion
    private String proxyHost
    private int proxyPort

    AWSServiceConfig(String aws_access_key, String aws_secret_key, String aws_region){
        this.awsAccessKey = aws_access_key
        this.awsSecretKey = aws_secret_key
        this.awsRegion = aws_region
    }

    AWSServiceConfig(String aws_access_key, String aws_secret_key, String aws_region, String proxy_host, int proxy_port){
        this(aws_access_key, aws_secret_key, aws_region)
        this.proxyHost = proxy_host
        this.proxyPort = proxy_port
    }

    AWSServiceConfig(Map<String, String> params){
        if(params == null || params.isEmpty())
            throw new IllegalArgumentException("Forgot to pass in parameters?")

        this.awsAccessKey = params.get("awsAccessKey")
        this.awsSecretKey = params.get("awsSecretKey")
        this.awsRegion = params.get("awsRegion")
        this.proxyHost = params.get("proxyHost")
        this.proxyPort = Integer.parseInt(params.getOrDefault("proxyPort", "0"))
    }

    String getAwsAccessKey() {
        return awsAccessKey
    }

    void setAwsAccessKey(String awsAccessKey) {
        this.awsAccessKey = awsAccessKey
    }

    String getAwsSecretKey() {
        return awsSecretKey
    }

    void setAwsSecretKey(String awsSecretKey) {
        this.awsSecretKey = awsSecretKey
    }

    String getAwsRegion() {
        return awsRegion
    }

    void setAwsRegion(String awsRegion) {
        this.awsRegion = awsRegion
    }

    String getProxyHost() {
        return proxyHost
    }

    void setProxyHost(String proxyHost) {
        this.proxyHost = proxyHost
    }

    int getProxyPort() {
        return proxyPort
    }

    void setProxyPort(int proxyPort) {
        this.proxyPort = proxyPort
    }
}
