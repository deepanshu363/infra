import jenkins.model.Jenkins
import hudson.model.Result

// Maintenance mode
Jenkins.instance.doQuietDown()

// Clear build queue
Jenkins.instance.queue.clear()

// Cancel running builds
Jenkins.instance.nodes.each { node ->
    (node.toComputer().executors + node.toComputer().oneOffExecutors).each { executor ->
        def attempt = 0
        while (executor.isBusy() && attempt < 10) {
            executor.inerrupt(Result.ABORTED)
            attempt++
            Thread.sleep(1000)
        }
    }
}

// Terminate Kubernetes pods
Jenkins.instance.clouds.each { cloud ->
    if (cloud instanceof org.csanchez.jenkins.plugins.kubernetes.KubernetesCloud) {
        Jenkins.instance.nodes.findAll { node ->
            node instanceof org.csanchez.jenkins.plugins.kubernetes.KubernetesSlave
        }.each { pod ->
            try {
                pod.terminate()
            } catch (Exception e) {
                return
            }
        }
    }
}

// Remove build nodes
Jenkins.instance.nodes.each { node ->
    
    // Safety check: Don't delete the master/built-in node
    if (node.nodeName != "") {
        try {
            Jenkins.get().removeNode(node)
        } catch (Exception e) {
            return
        }
    }
}

println(true)
