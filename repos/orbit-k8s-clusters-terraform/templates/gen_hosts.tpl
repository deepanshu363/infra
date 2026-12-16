[kubernetes_master_nodes]
${env}-k8s-master ansible_host=${master_ip}

[kubernetes_worker_nodes]
%{ for index, worker_centos_ip in worker_centos_ips ~}
${env}-k8s-worker-centos-${index} ansible_host=${worker_centos_ip}
%{ endfor ~}
%{ for index, worker_rhel_ip in worker_rhel_ips ~}
${env}-k8s-worker-rhel-${index} ansible_host=${worker_rhel_ip}
%{ endfor ~}

[kubernetes:children]
kubernetes_worker_nodes
kubernetes_master_nodes
