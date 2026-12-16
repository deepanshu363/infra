docker_login_username: %DOCKER_LOGIN_USERNAME%
docker_login_password: "%DOCKER_LOGIN_PASSWORD%"
docker_login_email: %DOCKER_LOGIN_EMAIL%

proxy_env:
  http_proxy: http://proxy.ess.gslb.entsec.com:9090
  https_proxy: http://proxy.ess.gslb.entsec.com:9090
  no_proxy: "${master_ip}"
  NO_PROXY: "${master_ip}"

label_nodes:
%{ for index, centos_node in centos_nodes ~}
- name: ${centos_node}
  label: nodeType=centos
%{ endfor ~}
%{ for index, rhel_node in rhel_nodes ~}
- name: ${rhel_node}
  label: nodeType=rhel
%{ endfor ~}
%{ for index, rhel_arm_node in rhel_arm_nodes ~}
- name: ${rhel_arm_node}
  label: nodeType=arm-rh
%{ endfor ~}
%{ for index, al_arm_node in al_arm_nodes ~}
- name: ${al_arm_node}
  label: nodeType=arm-al
%{ endfor ~}
