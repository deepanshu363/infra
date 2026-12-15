properties([buildDiscarder(logRotator(numToKeepStr: '30'))])
stage('Remove offline and idle nodes') {
  def allNodes = jenkins.model.Jenkins.instance.nodes
  def epoch_milis = System.currentTimeMillis()
  println "There are a total of ${allNodes.size()} connected agents."
  for (def node in allNodes) {
    if (node.computer.offline) {
      def hours_idle = (epoch_milis - node.computer.idleStartMilliseconds ) / (1000 * 60 * 60)
      println "Agent '${node.nodeName}' is offline for ${hours_idle} hours."
      if (hours_idle >= 1.0) {
        println "Removing agent '${node.nodeName}' due to inactivity."
        agent.RemoveNode(node.nodeName)
      }
    }
  }
}
