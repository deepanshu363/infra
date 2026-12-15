[kubernetes_worker_aws_nodes]
%{ for index, worker_rhelarm_ip in worker_rhelarm_ips ~}
${env}-k8s-worker-rhelarm-${index} ansible_host=${worker_rhelarm_ip}
%{ endfor ~}
%{ for index, worker_alarm_ip in worker_alarm_ips ~}
${env}-k8s-worker-alarm-${index} ansible_host=${worker_alarm_ip}
%{ endfor ~}
[kubernetes:children]
kubernetes_worker_aws_nodes